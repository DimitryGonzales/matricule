package br.edu.matricule.aplicacao;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import br.edu.matricule.dominio.Aluno;
import br.edu.matricule.dominio.CategoriaMatricula;
import br.edu.matricule.dominio.CurriculoSemestral;
import br.edu.matricule.dominio.InscricaoSemestral;
import br.edu.matricule.dominio.Matricula;
import br.edu.matricule.dominio.NotificacaoCobranca;
import br.edu.matricule.dominio.OfertaDisciplina;
import br.edu.matricule.dominio.Semestre;
import br.edu.matricule.dominio.SituacaoMatricula;
import br.edu.matricule.dominio.SituacaoOferta;
import br.edu.matricule.persistencia.DadosAcademicos;

import static br.edu.matricule.persistencia.DadosAcademicos.novoId;
import static br.edu.matricule.persistencia.DadosAcademicos.por;

@Service
public class MatriculasMongo implements Inscricoes, ConsultasAcademicas, FechamentoMatriculas {

    public static final int CAPACIDADE = 60;

    private final DadosAcademicos dados;
    private final Clock relogio;

    public MatriculasMongo(DadosAcademicos dados, Clock relogio) {
        this.dados = dados;
        this.relogio = relogio;
    }

    @Override
    public List<OfertaDisciplina> listarOfertas(String alunoId, String semestreId) {
        var aluno = dados.exigir(alunoId, Aluno.class);
        dados.exigir(semestreId, Semestre.class);
        return ofertasDoSemestre(semestreId, aluno.cursoId());
    }

    @Override
    public Optional<InscricaoSemestral> consultarInscricao(String alunoId, String semestreId) {
        var filtro = por("alunoId", alunoId).addCriteria(Criteria.where("semestreId").is(semestreId));
        return Optional.ofNullable(dados.mongo().findOne(filtro, InscricaoSemestral.class));
    }

    @Override
    public Registro registrar(String alunoId, String semestreId, List<String> primeiras, List<String> alternativas) {
        if (primeiras == null || alternativas == null || (primeiras.isEmpty() && alternativas.isEmpty())) {
            throw ErroAcademico.invalido("Selecione pelo menos uma disciplina.");
        }
        if (primeiras.size() > 4 || alternativas.size() > 2) {
            throw ErroAcademico.invalido("Informe até quatro primeiras opções e duas alternativas.");
        }
        return dados.transacao(() -> {
            verificarJanela(dados.bloquearSemestre(semestreId));
            var aluno = dados.exigir(alunoId, Aluno.class);
            var anterior = consultarInscricao(alunoId, semestreId).orElse(null);
            var matriculas = new ArrayList<>(anterior == null ? List.<Matricula>of() : anterior.matriculas());
            var vigentes = matriculas.stream().filter(this::vigente).toList();
            var primeirasVigentes = vigentes.stream().filter(m -> m.categoria() == CategoriaMatricula.PRIMEIRA_OPCAO).count();
            if (primeirasVigentes + primeiras.size() == 0) {
                throw ErroAcademico.invalido("Selecione ao menos uma primeira opção.");
            }
            if (primeirasVigentes + primeiras.size() > 4 || vigentes.size() - primeirasVigentes + alternativas.size() > 2) {
                throw ErroAcademico.conflito("LIMITE_ESCOLHAS", "A inscrição comporta quatro primeiras opções e duas alternativas.");
            }
            var disciplinas = new HashSet<String>();
            vigentes.forEach(m -> disciplinas.add(dados.exigir(m.ofertaId(), OfertaDisciplina.class).disciplinaId()));
            for (var ofertaId : primeiras) {
                var oferta = selecionarOferta(ofertaId, aluno, semestreId, disciplinas);
                reservarVaga(oferta.id());
                matriculas.add(novaMatricula(oferta, CategoriaMatricula.PRIMEIRA_OPCAO, SituacaoMatricula.REGISTRADA, matriculas));
            }
            for (var ofertaId : alternativas) {
                var oferta = selecionarOferta(ofertaId, aluno, semestreId, disciplinas);
                matriculas.add(novaMatricula(oferta, CategoriaMatricula.ALTERNATIVA, SituacaoMatricula.EM_ESPERA, matriculas));
            }
            var inscricao = salvar(anterior == null
                ? new InscricaoSemestral(novoId(), alunoId, semestreId, matriculas, relogio.instant())
                : atualizar(anterior, matriculas));
            var ofertasEfetivas = matriculas.stream().filter(this::efetiva).map(Matricula::ofertaId).toList();
            dados.mongo().insert(new NotificacaoCobranca(novoId(), inscricao.id(), alunoId, semestreId, ofertasEfetivas, 0, null));
            return new Registro(inscricao, anterior == null);
        });
    }

    @Override
    public InscricaoSemestral cancelarMatricula(String alunoId, String semestreId, String matriculaId) {
        return dados.transacao(() -> {
            verificarJanela(dados.bloquearSemestre(semestreId));
            var inscricao = consultarInscricao(alunoId, semestreId)
                .orElseThrow(() -> ErroAcademico.ausente("Inscrição não encontrada."));
            var matriculas = new ArrayList<>(inscricao.matriculas());
            for (int posicao = 0; posicao < matriculas.size(); posicao++) {
                var matricula = matriculas.get(posicao);
                if (!matricula.id().equals(matriculaId)) continue;
                if (matricula.situacao() == SituacaoMatricula.CANCELADA_PELO_ALUNO) return inscricao;
                if (efetiva(matricula)) {
                    var filtro = por("_id", matricula.ofertaId()).addCriteria(Criteria.where("totalMatriculados").gt(0));
                    var resultado = dados.mongo().updateFirst(filtro, new Update().inc("totalMatriculados", -1), OfertaDisciplina.class);
                    if (resultado.getMatchedCount() != 1) {
                        throw ErroAcademico.conflito("OCUPACAO_INCONSISTENTE", "Não foi possível liberar a vaga desta oferta.");
                    }
                }
                matriculas.set(posicao, situacao(matricula, SituacaoMatricula.CANCELADA_PELO_ALUNO));
                return salvar(atualizar(inscricao, matriculas));
            }
            throw ErroAcademico.ausente("Matrícula não encontrada.");
        });
    }

    @Override
    public List<OfertaDisciplina> listarTurmas(String professorId, String semestreId) {
        dados.exigir(semestreId, Semestre.class);
        return ofertasDoSemestre(semestreId, null).stream().filter(o -> professorId.equals(o.professorId())).toList();
    }

    @Override
    public List<Aluno> consultarInscritos(String professorId, String ofertaId) {
        var oferta = dados.exigir(ofertaId, OfertaDisciplina.class);
        if (!professorId.equals(oferta.professorId()) || oferta.situacao() == SituacaoOferta.RASCUNHO) {
            throw ErroAcademico.ausente("Turma não encontrada.");
        }
        var semestre = dados.exigir(oferta.curriculoId(), CurriculoSemestral.class).semestreId();
        var filtro = por("semestreId", semestre).addCriteria(Criteria.where("matriculas").elemMatch(
            Criteria.where("ofertaId").is(ofertaId).and("situacao")
                .in(SituacaoMatricula.REGISTRADA, SituacaoMatricula.CONFIRMADA)));
        var alunos = dados.mongo().find(filtro, InscricaoSemestral.class).stream().map(InscricaoSemestral::alunoId).toList();
        return dados.mongo().find(Query.query(Criteria.where("_id").in(alunos)).with(Sort.by("nome")), Aluno.class);
    }

    @Override
    public List<OfertaDisciplina> consultarFechamento(String semestreId) {
        if (dados.exigir(semestreId, Semestre.class).consolidadoEm() == null) {
            throw ErroAcademico.conflito("FECHAMENTO_PENDENTE", "O semestre ainda não foi consolidado.");
        }
        return ofertasDoSemestre(semestreId, null);
    }

    @Override
    public void consolidar(String semestreId) {
        dados.transacao(() -> {
            var semestre = dados.bloquearSemestre(semestreId);
            if (semestre.consolidadoEm() != null) return null;
            if (semestre.periodoMatricula() == null || relogio.instant().isBefore(semestre.periodoMatricula().fim())) {
                throw ErroAcademico.conflito("PERIODO_NAO_ENCERRADO", "O fechamento só pode ocorrer após o término do período.");
            }

            var ofertas = new LinkedHashMap<String, OfertaDisciplina>();
            ofertasDoSemestre(semestreId, null).forEach(o -> ofertas.put(o.id(), o));
            var totais = new HashMap<String, Integer>();
            ofertas.values().forEach(o -> totais.put(o.id(), o.totalMatriculados()));
            var inscricoes = dados.mongo().find(por("semestreId", semestreId).with(Sort.by("criadaEm", "_id")), InscricaoSemestral.class);
            for (var inscricao : inscricoes) {
                var matriculas = consolidarEscolhas(inscricao, ofertas, totais);
                salvar(atualizar(inscricao, matriculas));
            }
            ofertas.values().forEach(oferta -> dados.mongo().updateFirst(por("_id", oferta.id()), new Update()
                .set("situacao", oferta.totalMatriculados() >= 3 ? SituacaoOferta.ATIVA : SituacaoOferta.CANCELADA)
                .set("totalMatriculados", totais.get(oferta.id())), OfertaDisciplina.class));
            dados.mongo().updateFirst(por("_id", semestreId), new Update().set("consolidadoEm", relogio.instant()), Semestre.class);
            return null;
        });
    }

    private List<Matricula> consolidarEscolhas(
        InscricaoSemestral inscricao, java.util.Map<String, OfertaDisciplina> ofertas, java.util.Map<String, Integer> totais
    ) {
        var reposicoes = inscricao.matriculas().stream().filter(this::efetiva)
            .filter(m -> ofertas.get(m.ofertaId()).totalMatriculados() < 3).count();
        var resultado = new ArrayList<Matricula>();
        for (var matricula : inscricao.matriculas()) {
            if (!vigente(matricula)) {
                resultado.add(matricula);
                continue;
            }
            var ofertaId = matricula.ofertaId();
            var viavel = ofertas.get(ofertaId).totalMatriculados() >= 3;
            var estado = SituacaoMatricula.OFERTA_CANCELADA;
            if (viavel && efetiva(matricula)) {
                estado = SituacaoMatricula.CONFIRMADA;
            } else if (viavel && reposicoes > 0 && totais.get(ofertaId) < CAPACIDADE) {
                totais.compute(ofertaId, (id, total) -> total + 1);
                reposicoes--;
                estado = SituacaoMatricula.CONFIRMADA;
            } else if (viavel) {
                estado = SituacaoMatricula.ALTERNATIVA_NAO_CONTEMPLADA;
            }
            resultado.add(situacao(matricula, estado));
        }
        return resultado;
    }

    private List<OfertaDisciplina> ofertasDoSemestre(String semestreId, String cursoId) {
        var filtro = por("semestreId", semestreId);
        if (cursoId != null) filtro.addCriteria(Criteria.where("cursoId").is(cursoId));
        var curriculos = dados.mongo().find(filtro, CurriculoSemestral.class).stream().map(CurriculoSemestral::id).toList();
        return dados.mongo().find(Query.query(Criteria.where("curriculoId").in(curriculos)
            .and("situacao").ne(SituacaoOferta.RASCUNHO)).with(Sort.by("turma", "_id")), OfertaDisciplina.class);
    }

    private OfertaDisciplina selecionarOferta(String ofertaId, Aluno aluno, String semestreId, HashSet<String> disciplinas) {
        var oferta = dados.exigir(ofertaId, OfertaDisciplina.class);
        var curriculo = dados.exigir(oferta.curriculoId(), CurriculoSemestral.class);
        if (!curriculo.semestreId().equals(semestreId) || !curriculo.cursoId().equals(aluno.cursoId())
            || oferta.situacao() != SituacaoOferta.PUBLICADA) {
            throw ErroAcademico.ausente("Oferta indisponível para este curso e semestre.");
        }
        if (!disciplinas.add(oferta.disciplinaId())) {
            throw ErroAcademico.conflito("DISCIPLINA_DUPLICADA", "Uma disciplina só pode ser escolhida uma vez no semestre.");
        }
        return oferta;
    }

    private void reservarVaga(String ofertaId) {
        var filtro = por("_id", ofertaId).addCriteria(Criteria.where("totalMatriculados").lt(CAPACIDADE));
        var resultado = dados.mongo().updateFirst(filtro, new Update().inc("totalMatriculados", 1), OfertaDisciplina.class);
        if (resultado.getMatchedCount() != 1) {
            throw ErroAcademico.conflito("OFERTA_LOTADA", "Uma das ofertas atingiu o limite de 60 matrículas.");
        }
    }

    private void verificarJanela(Semestre semestre) {
        var agora = relogio.instant();
        var periodo = semestre.periodoMatricula();
        if (periodo == null || semestre.consolidadoEm() != null
            || agora.isBefore(periodo.inicio()) || !agora.isBefore(periodo.fim())) {
            throw ErroAcademico.conflito("PERIODO_FECHADO", "O período de matrícula está fechado.");
        }
    }

    private boolean vigente(Matricula matricula) {
        return efetiva(matricula) || matricula.situacao() == SituacaoMatricula.EM_ESPERA;
    }

    private boolean efetiva(Matricula matricula) {
        return matricula.situacao() == SituacaoMatricula.REGISTRADA || matricula.situacao() == SituacaoMatricula.CONFIRMADA;
    }

    private Matricula novaMatricula(OfertaDisciplina oferta, CategoriaMatricula categoria, SituacaoMatricula situacao,
                                    List<Matricula> matriculas) {
        int ordem = matriculas.stream().filter(m -> m.categoria() == categoria)
            .mapToInt(Matricula::ordemPreferencia).max().orElse(0) + 1;
        return new Matricula(novoId(), oferta.id(), categoria, ordem, situacao);
    }

    private Matricula situacao(Matricula matricula, SituacaoMatricula situacao) {
        return new Matricula(matricula.id(), matricula.ofertaId(), matricula.categoria(), matricula.ordemPreferencia(), situacao);
    }

    private InscricaoSemestral atualizar(InscricaoSemestral inscricao, List<Matricula> matriculas) {
        return new InscricaoSemestral(inscricao.id(), inscricao.alunoId(), inscricao.semestreId(), matriculas, inscricao.criadaEm());
    }

    private InscricaoSemestral salvar(InscricaoSemestral inscricao) {
        return dados.mongo().save(inscricao);
    }
}
