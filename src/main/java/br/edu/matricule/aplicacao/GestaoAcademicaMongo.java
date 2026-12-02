package br.edu.matricule.aplicacao;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import br.edu.matricule.dominio.Aluno;
import br.edu.matricule.dominio.CurriculoSemestral;
import br.edu.matricule.dominio.Curso;
import br.edu.matricule.dominio.Disciplina;
import br.edu.matricule.dominio.OfertaDisciplina;
import br.edu.matricule.dominio.Perfil;
import br.edu.matricule.dominio.PeriodoMatricula;
import br.edu.matricule.dominio.Professor;
import br.edu.matricule.dominio.Semestre;
import br.edu.matricule.dominio.SituacaoOferta;
import br.edu.matricule.dominio.Usuario;
import br.edu.matricule.persistencia.DadosAcademicos;

import static br.edu.matricule.persistencia.DadosAcademicos.novoId;
import static br.edu.matricule.persistencia.DadosAcademicos.por;

@Service
public class GestaoAcademicaMongo implements GestaoAcademica {

    private final DadosAcademicos dados;
    private final Clock relogio;

    public GestaoAcademicaMongo(DadosAcademicos dados, Clock relogio) {
        this.dados = dados;
        this.relogio = relogio;
    }

    @Override
    public List<Curso> listarCursos() {
        return dados.listar(Curso.class, "nome");
    }

    @Override
    public Curso salvarCurso(Curso curso) {
        var id = idParaSalvar(curso.id(), Curso.class);
        var disciplinas = disciplinasValidas(curso.disciplinaIds());
        if (curso.creditos() < 0) throw ErroAcademico.invalido("Os créditos não podem ser negativos.");
        return dados.mongo().save(new Curso(id, texto(curso.nome(), "nome do curso"), curso.creditos(), disciplinas));
    }

    @Override
    public List<Disciplina> listarDisciplinas() {
        return dados.listar(Disciplina.class, "codigo");
    }

    @Override
    public Disciplina salvarDisciplina(Disciplina disciplina) {
        var id = idParaSalvar(disciplina.id(), Disciplina.class);
        return dados.mongo().save(new Disciplina(id, texto(disciplina.codigo(), "código"), texto(disciplina.nome(), "nome")));
    }

    @Override
    public List<Aluno> listarAlunos() {
        return dados.listar(Aluno.class, "nome");
    }

    @Override
    public Aluno salvarAluno(Aluno aluno) {
        var id = idParaSalvar(aluno.id(), Aluno.class);
        verificarConta(aluno.usuarioId(), Perfil.ALUNO);
        dados.exigir(aluno.cursoId(), Curso.class);
        return dados.mongo().save(new Aluno(id, aluno.usuarioId(), texto(aluno.nome(), "nome"),
            texto(aluno.registroAcademico(), "registro acadêmico"), aluno.cursoId()));
    }

    @Override
    public List<Professor> listarProfessores() {
        return dados.listar(Professor.class, "nome");
    }

    @Override
    public Professor salvarProfessor(Professor professor) {
        var id = idParaSalvar(professor.id(), Professor.class);
        verificarConta(professor.usuarioId(), Perfil.PROFESSOR);
        return dados.mongo().save(new Professor(id, professor.usuarioId(),
            texto(professor.nome(), "nome"), texto(professor.identificador(), "identificador")));
    }

    @Override
    public List<Semestre> listarSemestres() {
        return dados.listar(Semestre.class, "codigo");
    }

    @Override
    public Semestre salvarSemestre(Semestre semestre) {
        var codigo = texto(semestre.codigo(), "código do semestre");
        dados.prepararIndices();
        if (semestre.id() == null) {
            return dados.mongo().insert(new Semestre(novoId(), codigo, null, null));
        }
        return dados.transacao(() -> {
            var atual = dados.bloquearSemestre(semestre.id());
            dados.mongo().updateFirst(por("_id", atual.id()), new Update().set("codigo", codigo), Semestre.class);
            return new Semestre(atual.id(), codigo, atual.periodoMatricula(), atual.consolidadoEm());
        });
    }

    @Override
    public Optional<CurriculoSemestral> consultarCurriculo(String cursoId, String semestreId) {
        var filtro = por("cursoId", cursoId);
        filtro.addCriteria(org.springframework.data.mongodb.core.query.Criteria.where("semestreId").is(semestreId));
        return Optional.ofNullable(dados.mongo().findOne(filtro, CurriculoSemestral.class));
    }

    @Override
    public CurriculoSemestral salvarCurriculo(CurriculoSemestral curriculo) {
        return dados.transacao(() -> {
            verificarPlanejamento(dados.bloquearSemestre(curriculo.semestreId()));
            var curso = dados.exigir(curriculo.cursoId(), Curso.class);
            var disciplinas = disciplinasValidas(curriculo.disciplinaIds());
            if (!curso.disciplinaIds().containsAll(disciplinas)) {
                throw ErroAcademico.invalido("Selecione disciplinas pertencentes ao curso.");
            }
            var id = consultarCurriculo(curso.id(), curriculo.semestreId()).map(CurriculoSemestral::id).orElseGet(DadosAcademicos::novoId);
            if (listarOfertas(id).stream().anyMatch(oferta -> !disciplinas.contains(oferta.disciplinaId()))) {
                throw ErroAcademico.conflito("DISCIPLINA_OFERTADA", "Mantenha no currículo as disciplinas com oferta.");
            }
            return dados.mongo().save(new CurriculoSemestral(id, curso.id(), curriculo.semestreId(), disciplinas));
        });
    }

    @Override
    public List<OfertaDisciplina> listarOfertas(String curriculoId) {
        return dados.mongo().find(por("curriculoId", curriculoId), OfertaDisciplina.class);
    }

    @Override
    public OfertaDisciplina salvarOferta(OfertaDisciplina oferta) {
        var curriculo = dados.exigir(oferta.curriculoId(), CurriculoSemestral.class);
        return dados.transacao(() -> {
            verificarPlanejamento(dados.bloquearSemestre(curriculo.semestreId()));
            var atualCurriculo = dados.exigir(oferta.curriculoId(), CurriculoSemestral.class);
            if (!atualCurriculo.disciplinaIds().contains(oferta.disciplinaId())) {
                throw ErroAcademico.invalido("Selecione uma disciplina do currículo.");
            }
            if (oferta.professorId() != null) dados.exigir(oferta.professorId(), Professor.class);
            var atual = oferta.id() == null ? null : dados.exigir(oferta.id(), OfertaDisciplina.class);
            if (atual != null && !atual.curriculoId().equals(atualCurriculo.id())) {
                throw ErroAcademico.ausente("Oferta não encontrada no currículo.");
            }
            if (atual != null && atual.situacao() != SituacaoOferta.RASCUNHO) {
                throw ErroAcademico.conflito("OFERTA_PUBLICADA", "A oferta já foi publicada.");
            }
            return dados.mongo().save(new OfertaDisciplina(atual == null ? novoId() : atual.id(),
                atualCurriculo.id(), oferta.disciplinaId(), oferta.professorId(),
                texto(oferta.turma(), "turma"), 0, SituacaoOferta.RASCUNHO));
        });
    }

    @Override
    public List<OfertaDisciplina> publicarOfertas(String curriculoId) {
        var curriculo = dados.exigir(curriculoId, CurriculoSemestral.class);
        return dados.transacao(() -> {
            verificarPlanejamento(dados.bloquearSemestre(curriculo.semestreId()));
            var ofertas = listarOfertas(curriculoId);
            if (ofertas.isEmpty() || ofertas.stream().anyMatch(oferta -> oferta.professorId() == null)) {
                throw ErroAcademico.invalido("Cadastre as ofertas e atribua um professor a cada turma.");
            }
            var filtro = por("curriculoId", curriculoId);
            filtro.addCriteria(org.springframework.data.mongodb.core.query.Criteria.where("situacao").is(SituacaoOferta.RASCUNHO));
            dados.mongo().updateMulti(filtro, new Update().set("situacao", SituacaoOferta.PUBLICADA), OfertaDisciplina.class);
            return listarOfertas(curriculoId);
        });
    }

    @Override
    public Semestre configurarPeriodo(String semestreId, PeriodoMatricula periodo) {
        if (periodo == null || periodo.inicio() == null || periodo.fim() == null
            || !periodo.inicio().isBefore(periodo.fim())) {
            throw ErroAcademico.invalido("O término deve ser posterior ao início do período.");
        }
        return dados.transacao(() -> {
            var semestre = dados.bloquearSemestre(semestreId);
            verificarPlanejamento(semestre);
            dados.mongo().updateFirst(por("_id", semestreId),
                new Update().set("periodoMatricula", periodo), Semestre.class);
            return new Semestre(semestre.id(), semestre.codigo(), periodo, semestre.consolidadoEm());
        });
    }

    private void verificarPlanejamento(Semestre semestre) {
        if (semestre.consolidadoEm() != null || (semestre.periodoMatricula() != null
            && !relogio.instant().isBefore(semestre.periodoMatricula().fim()))) {
            throw ErroAcademico.conflito("PERIODO_ENCERRADO", "O período de matrícula já terminou.");
        }
    }

    private List<String> disciplinasValidas(List<String> ids) {
        if (ids == null || new HashSet<>(ids).size() != ids.size()) {
            throw ErroAcademico.invalido("Informe uma lista de disciplinas sem duplicidade.");
        }
        ids.forEach(id -> dados.exigir(id, Disciplina.class));
        return List.copyOf(ids);
    }

    private void verificarConta(String usuarioId, Perfil perfil) {
        if (dados.exigir(usuarioId, Usuario.class).perfil() != perfil) {
            throw ErroAcademico.invalido("A conta deve ter o perfil " + perfil.name() + ".");
        }
    }

    private <T> String idParaSalvar(String id, Class<T> tipo) {
        dados.prepararIndices();
        if (id == null) return novoId();
        dados.exigir(id, tipo);
        return id;
    }

    private String texto(String valor, String campo) {
        if (valor == null || valor.isBlank() || valor.strip().length() > 160) {
            throw ErroAcademico.invalido("Informe " + campo + " com até 160 caracteres.");
        }
        return valor.strip();
    }
}
