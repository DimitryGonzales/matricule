package br.edu.matricule.web;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import br.edu.matricule.aplicacao.MatriculasMongo;
import br.edu.matricule.dominio.CategoriaMatricula;
import br.edu.matricule.dominio.Disciplina;
import br.edu.matricule.dominio.InscricaoSemestral;
import br.edu.matricule.dominio.Matricula;
import br.edu.matricule.dominio.OfertaDisciplina;
import br.edu.matricule.dominio.Professor;
import br.edu.matricule.dominio.SituacaoMatricula;
import br.edu.matricule.dominio.SituacaoOferta;
import br.edu.matricule.persistencia.DadosAcademicos;

@Component
public class RespostasAcademicas {

    private final DadosAcademicos dados;

    public RespostasAcademicas(DadosAcademicos dados) {
        this.dados = dados;
    }

    public List<Oferta> ofertas(List<OfertaDisciplina> ofertas) {
        if (ofertas.isEmpty()) return List.of();
        var disciplinas = dados.mongo().find(Query.query(Criteria.where("_id").in(
            ofertas.stream().map(OfertaDisciplina::disciplinaId).distinct().toList())), Disciplina.class)
            .stream().collect(Collectors.toMap(Disciplina::id, Function.identity()));
        var professores = dados.mongo().find(Query.query(Criteria.where("_id").in(
            ofertas.stream().map(OfertaDisciplina::professorId).filter(java.util.Objects::nonNull).distinct().toList())),
            Professor.class).stream().collect(Collectors.toMap(Professor::id, Professor::nome));
        return ofertas.stream().map(oferta -> {
            var disciplina = disciplinas.get(oferta.disciplinaId());
            var vagas = oferta.situacao() == SituacaoOferta.PUBLICADA
                ? Math.max(0, MatriculasMongo.CAPACIDADE - oferta.totalMatriculados()) : 0;
            return new Oferta(oferta.id(), oferta.disciplinaId(), disciplina.codigo(), disciplina.nome(),
                oferta.professorId(), professores.get(oferta.professorId()), oferta.turma(),
                oferta.totalMatriculados(), vagas, oferta.situacao());
        }).toList();
    }

    public Inscricao inscricao(InscricaoSemestral inscricao) {
        var ofertas = dados.mongo().find(Query.query(Criteria.where("_id").in(
            inscricao.matriculas().stream().map(Matricula::ofertaId).distinct().toList())), OfertaDisciplina.class);
        var porId = ofertas(ofertas).stream().collect(Collectors.toMap(Oferta::id, Function.identity()));
        var matriculas = inscricao.matriculas().stream().map(matricula -> {
            var oferta = porId.get(matricula.ofertaId());
            return new Escolha(matricula.id(), matricula.ofertaId(), matricula.categoria(), matricula.ordemPreferencia(),
                matricula.situacao(), oferta == null ? "Oferta indisponível" : oferta.nomeDisciplina(),
                oferta == null ? null : oferta.turma());
        }).toList();
        return new Inscricao(inscricao.id(), inscricao.semestreId(), matriculas);
    }

    public record Oferta(String id, String disciplinaId, String codigoDisciplina, String nomeDisciplina,
                        String professorId, String professorNome, String turma, int totalMatriculados,
                        int vagasDisponiveis, SituacaoOferta situacao) {
    }

    public record Inscricao(String id, String semestreId, List<Escolha> matriculas) {
    }

    public record Escolha(String id, String ofertaId, CategoriaMatricula categoria, int ordemPreferencia,
                          SituacaoMatricula situacao, String nomeDisciplina, String turma) {
    }
}
