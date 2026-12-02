package br.edu.matricule.web;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.edu.matricule.aplicacao.Autenticacao.Identidade;
import br.edu.matricule.aplicacao.ConsultasAcademicas;
import br.edu.matricule.aplicacao.ErroAcademico;
import br.edu.matricule.aplicacao.GestaoAcademica;
import br.edu.matricule.aplicacao.Inscricoes;
import br.edu.matricule.dominio.Aluno;
import br.edu.matricule.dominio.Professor;
import br.edu.matricule.dominio.Semestre;
import br.edu.matricule.persistencia.DadosAcademicos;

import static br.edu.matricule.persistencia.DadosAcademicos.por;

@RestController
@RequestMapping("/api")
public class PortalAcademicoController {

    private final DadosAcademicos dados;
    private final GestaoAcademica gestao;
    private final Inscricoes inscricoes;
    private final ConsultasAcademicas consultas;
    private final RespostasAcademicas respostas;

    public PortalAcademicoController(DadosAcademicos dados, GestaoAcademica gestao, Inscricoes inscricoes,
                                     ConsultasAcademicas consultas, RespostasAcademicas respostas) {
        this.dados = dados;
        this.gestao = gestao;
        this.inscricoes = inscricoes;
        this.consultas = consultas;
        this.respostas = respostas;
    }

    @GetMapping("/semestres")
    public List<Semestre> semestres() {
        return gestao.listarSemestres();
    }

    @GetMapping("/aluno/semestres/{semestreId}/ofertas")
    public List<RespostasAcademicas.Oferta> ofertas(@AuthenticationPrincipal Identidade identidade, @PathVariable String semestreId) {
        return respostas.ofertas(inscricoes.listarOfertas(aluno(identidade).id(), semestreId));
    }

    @GetMapping("/aluno/semestres/{semestreId}/inscricao")
    public RespostasAcademicas.Inscricao inscricao(@AuthenticationPrincipal Identidade identidade, @PathVariable String semestreId) {
        return inscricoes.consultarInscricao(aluno(identidade).id(), semestreId).map(respostas::inscricao)
            .orElseThrow(() -> ErroAcademico.ausente("Inscrição não encontrada."));
    }

    @PostMapping("/aluno/semestres/{semestreId}/inscricao")
    public ResponseEntity<RespostasAcademicas.Inscricao> registrar(
        @AuthenticationPrincipal Identidade identidade, @PathVariable String semestreId, @RequestBody Escolhas escolhas
    ) {
        var registro = inscricoes.registrar(aluno(identidade).id(), semestreId, escolhas.primeirasOpcoes(), escolhas.alternativas());
        return ResponseEntity.status(registro.criada() ? 201 : 200).body(respostas.inscricao(registro.inscricao()));
    }

    @DeleteMapping("/aluno/semestres/{semestreId}/inscricao/matriculas/{matriculaId}")
    public RespostasAcademicas.Inscricao cancelar(
        @AuthenticationPrincipal Identidade identidade, @PathVariable String semestreId, @PathVariable String matriculaId
    ) {
        return respostas.inscricao(inscricoes.cancelarMatricula(aluno(identidade).id(), semestreId, matriculaId));
    }

    @GetMapping("/professor/semestres/{semestreId}/turmas")
    public List<RespostasAcademicas.Oferta> turmas(@AuthenticationPrincipal Identidade identidade, @PathVariable String semestreId) {
        return respostas.ofertas(consultas.listarTurmas(professor(identidade).id(), semestreId));
    }

    @GetMapping("/professor/turmas/{ofertaId}/inscritos")
    public List<Inscrito> inscritos(@AuthenticationPrincipal Identidade identidade, @PathVariable String ofertaId) {
        return consultas.consultarInscritos(professor(identidade).id(), ofertaId).stream()
            .map(aluno -> new Inscrito(aluno.id(), aluno.nome(), aluno.registroAcademico())).toList();
    }

    private Aluno aluno(Identidade identidade) {
        var aluno = dados.mongo().findOne(por("usuarioId", identidade.usuarioId()), Aluno.class);
        if (aluno == null) {
            throw new ErroAcademico(404, "CONTA_SEM_VINCULO", "Solicite à secretaria o vínculo da conta com o cadastro de aluno.");
        }
        return aluno;
    }

    private Professor professor(Identidade identidade) {
        var professor = dados.mongo().findOne(por("usuarioId", identidade.usuarioId()), Professor.class);
        if (professor == null) {
            throw new ErroAcademico(404, "CONTA_SEM_VINCULO", "Solicite à secretaria o vínculo da conta com o cadastro de professor.");
        }
        return professor;
    }

    public record Escolhas(List<String> primeirasOpcoes, List<String> alternativas) {
    }

    public record Inscrito(String alunoId, String nome, String registroAcademico) {
    }
}
