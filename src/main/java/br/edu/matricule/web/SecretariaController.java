package br.edu.matricule.web;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.edu.matricule.aplicacao.ConsultasAcademicas;
import br.edu.matricule.aplicacao.ErroAcademico;
import br.edu.matricule.aplicacao.FechamentoMatriculas;
import br.edu.matricule.aplicacao.GestaoAcademica;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static br.edu.matricule.persistencia.DadosAcademicos.por;

@RestController
@RequestMapping("/api/secretaria")
public class SecretariaController {

    private final GestaoAcademica gestao;
    private final ConsultasAcademicas consultas;
    private final FechamentoMatriculas fechamento;
    private final DadosAcademicos dados;
    private final RespostasAcademicas respostas;
    private final ObjectMapper json;

    public SecretariaController(GestaoAcademica gestao, ConsultasAcademicas consultas,
                                 FechamentoMatriculas fechamento, DadosAcademicos dados,
                                 RespostasAcademicas respostas, ObjectMapper json) {
        this.gestao = gestao;
        this.consultas = consultas;
        this.fechamento = fechamento;
        this.dados = dados;
        this.respostas = respostas;
        this.json = json;
    }

    @GetMapping("/{recurso}")
    public List<?> listar(@PathVariable String recurso) {
        return switch (recurso) {
            case "cursos" -> gestao.listarCursos();
            case "disciplinas" -> gestao.listarDisciplinas();
            case "alunos" -> gestao.listarAlunos();
            case "professores" -> gestao.listarProfessores();
            case "semestres" -> gestao.listarSemestres();
            default -> throw ErroAcademico.ausente("Cadastro não encontrado.");
        };
    }

    @PostMapping("/{recurso}")
    public ResponseEntity<?> criar(@PathVariable String recurso, @RequestBody JsonNode corpo) {
        return ResponseEntity.status(201).body(salvar(recurso, null, corpo));
    }

    @PutMapping("/{recurso}/{id}")
    public Object atualizar(@PathVariable String recurso, @PathVariable String id, @RequestBody JsonNode corpo) {
        return salvar(recurso, id, corpo);
    }

    @GetMapping("/contas")
    public List<Conta> contas(@RequestParam Perfil perfil) {
        if (perfil == Perfil.SECRETARIA) throw ErroAcademico.invalido("Selecione um perfil de aluno ou professor.");
        return dados.mongo().find(por("perfil", perfil), Usuario.class).stream()
            .map(usuario -> new Conta(usuario.id(), usuario.login())).toList();
    }

    @PutMapping("/semestres/{semestreId}/periodo")
    public Semestre periodo(@PathVariable String semestreId, @RequestBody PeriodoMatricula periodo) {
        return gestao.configurarPeriodo(semestreId, periodo);
    }

    @GetMapping("/semestres/{semestreId}/curriculos")
    public Curriculo consultarCurriculo(@PathVariable String semestreId, @RequestParam String cursoId) {
        var curriculo = gestao.consultarCurriculo(cursoId, semestreId)
            .orElseThrow(() -> ErroAcademico.ausente("Currículo não encontrado."));
        return new Curriculo(curriculo, respostas.ofertas(gestao.listarOfertas(curriculo.id())));
    }

    @PutMapping("/semestres/{semestreId}/curriculos/{cursoId}")
    public ResponseEntity<CurriculoSemestral> salvarCurriculo(
        @PathVariable String semestreId, @PathVariable String cursoId, @RequestBody Disciplinas disciplinas
    ) {
        var existe = gestao.consultarCurriculo(cursoId, semestreId).isPresent();
        var curriculo = gestao.salvarCurriculo(new CurriculoSemestral(null, cursoId, semestreId, disciplinas.disciplinaIds()));
        return ResponseEntity.status(existe ? 200 : 201).body(curriculo);
    }

    @PostMapping("/curriculos/{curriculoId}/ofertas")
    public ResponseEntity<RespostasAcademicas.Oferta> criarOferta(@PathVariable String curriculoId, @RequestBody Oferta entrada) {
        return ResponseEntity.status(201).body(salvarOferta(curriculoId, null, entrada));
    }

    @PutMapping("/curriculos/{curriculoId}/ofertas/{ofertaId}")
    public RespostasAcademicas.Oferta editarOferta(
        @PathVariable String curriculoId, @PathVariable String ofertaId, @RequestBody Oferta entrada
    ) {
        return salvarOferta(curriculoId, ofertaId, entrada);
    }

    @PostMapping("/curriculos/{curriculoId}/publicacao")
    public List<RespostasAcademicas.Oferta> publicar(@PathVariable String curriculoId) {
        return respostas.ofertas(gestao.publicarOfertas(curriculoId));
    }

    @GetMapping("/semestres/{semestreId}/resultado")
    public List<RespostasAcademicas.Oferta> resultado(@PathVariable String semestreId) {
        return respostas.ofertas(consultas.consultarFechamento(semestreId));
    }

    @PostMapping("/semestres/{semestreId}/fechamento")
    public List<RespostasAcademicas.Oferta> fechar(@PathVariable String semestreId) {
        fechamento.consolidar(semestreId);
        return resultado(semestreId);
    }

    private Object salvar(String recurso, String id, JsonNode corpo) {
        if (!corpo.isObject()) throw ErroAcademico.invalido("Envie os dados do cadastro em JSON.");
        return switch (recurso) {
            case "cursos" -> {
                var entrada = json.treeToValue(corpo, Curso.class);
                if (!corpo.path("creditos").isIntegralNumber() || !corpo.path("creditos").canConvertToInt()) {
                    throw ErroAcademico.invalido("Informe a quantidade de créditos como um número inteiro.");
                }
                yield gestao.salvarCurso(new Curso(id, entrada.nome(), entrada.creditos(), entrada.disciplinaIds()));
            }
            case "disciplinas" -> {
                var entrada = json.treeToValue(corpo, Disciplina.class);
                yield gestao.salvarDisciplina(new Disciplina(id, entrada.codigo(), entrada.nome()));
            }
            case "alunos" -> {
                var entrada = json.treeToValue(corpo, Aluno.class);
                yield gestao.salvarAluno(new Aluno(id, entrada.usuarioId(), entrada.nome(),
                    entrada.registroAcademico(), entrada.cursoId()));
            }
            case "professores" -> {
                var entrada = json.treeToValue(corpo, Professor.class);
                yield gestao.salvarProfessor(new Professor(id, entrada.usuarioId(), entrada.nome(), entrada.identificador()));
            }
            case "semestres" -> gestao.salvarSemestre(new Semestre(id, json.treeToValue(corpo, Semestre.class).codigo(), null, null));
            default -> throw ErroAcademico.ausente("Cadastro não encontrado.");
        };
    }

    private RespostasAcademicas.Oferta salvarOferta(String curriculoId, String ofertaId, Oferta entrada) {
        var oferta = gestao.salvarOferta(new OfertaDisciplina(ofertaId, curriculoId,
            entrada.disciplinaId(), entrada.professorId(), entrada.turma(), 0, SituacaoOferta.RASCUNHO));
        return respostas.ofertas(List.of(oferta)).getFirst();
    }

    public record Conta(String id, String login) {
    }

    public record Curriculo(CurriculoSemestral curriculo, List<RespostasAcademicas.Oferta> ofertas) {
    }

    public record Disciplinas(List<String> disciplinaIds) {
    }

    public record Oferta(String disciplinaId, String professorId, String turma) {
    }
}
