package br.edu.matricule.web;

import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import com.sun.net.httpserver.HttpServer;

import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import br.edu.matricule.cobranca.CobrancasIntegradas;
import br.edu.matricule.cobranca.EntregasCobranca;
import br.edu.matricule.dominio.Aluno;
import br.edu.matricule.dominio.CategoriaMatricula;
import br.edu.matricule.dominio.InscricaoSemestral;
import br.edu.matricule.dominio.Matricula;
import br.edu.matricule.dominio.NotificacaoCobranca;
import br.edu.matricule.dominio.OfertaDisciplina;
import br.edu.matricule.dominio.Perfil;
import br.edu.matricule.dominio.SituacaoMatricula;
import br.edu.matricule.dominio.Usuario;
import br.edu.matricule.persistencia.DadosAcademicos;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static br.edu.matricule.persistencia.DadosAcademicos.por;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest(properties = {"matricule.rotinas.ativas=false", "matricule.cobranca.url="})
@AutoConfigureMockMvc
@Import(AceiteAcademicoTest.Configuracao.class)
@EnabledIfEnvironmentVariable(named = "MATRICULE_TEST_MONGO_URI", matches = ".+")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class AceiteAcademicoTest {

    private static final String BANCO = "matricule_aceite_" + UUID.randomUUID().toString().replace("-", "");
    private static final String SENHA = "conta-ficticia-aceite";
    private static final String SECRETARIA = "/api/secretaria";
    private static final Instant INICIO = Instant.parse("2027-02-01T12:00:00Z");
    private static final Instant FIM = INICIO.plusSeconds(3_600);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MongoTemplate mongo;
    @Autowired PasswordEncoder senhas;
    @Autowired DadosAcademicos dados;
    @Autowired RelogioTeste relogio;

    @DynamicPropertySource
    static void mongoDeAceite(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.mongodb.uri", () -> System.getenv("MATRICULE_TEST_MONGO_URI"));
        propriedades.add("spring.mongodb.database", () -> BANCO);
    }

    @BeforeEach
    void iniciarCenario() {
        assertEquals(BANCO, mongo.getDb().getName());
        relogio.agora = INICIO;
        mongo.remove(new Query(), NotificacaoCobranca.class);
    }

    @AfterAll
    void removerBancoDoTeste() {
        assertEquals(BANCO, mongo.getDb().getName());
        mongo.getDb().drop();
    }

    @Test
    void cadastroPublicoCriaEAutenticaOsTresPerfis() throws Exception {
        for (var perfil : Perfil.values()) {
            var sessao = new MockHttpSession();
            var login = "cadastro-" + id();
            var credenciais = Map.of("login", login, "senha", SENHA);
            var criada = enviar(sessao, HttpMethod.POST, "/api/cadastro",
                Map.of("login", login, "senha", SENHA, "perfil", perfil.name()), 201);
            assertEquals(perfil.name(), criada.get("perfil").asText());
            assertNull(criada.get("senhaHash"));
            var conta = mongo.findById(criada.get("id").asText(), Usuario.class);
            assertNotNull(conta);
            assertNotEquals(SENHA, conta.senhaHash());
            assertEquals(perfil.name(), enviar(sessao, HttpMethod.POST, "/api/sessao", credenciais, 200)
                .get("perfil").asText());
        }
    }

    @Test
    void cadastrosPublicacaoEIsolamentoDoSemestre() throws Exception {
        var cenario = cenario(2);
        var aluno = aluno(cenario);
        var secretaria = cenario.secretaria();
        var disciplina = cenario.disciplinas().getFirst();
        enviar(secretaria, HttpMethod.PUT, SECRETARIA + "/disciplinas/" + disciplina,
            Map.of("nome", "Disciplina revisada", "codigo", "REV-" + id()), 200);
        var curso = enviar(secretaria, HttpMethod.PUT, SECRETARIA + "/cursos/" + cenario.curso(),
            Map.of("nome", "Computação revisada", "creditos", 1800, "disciplinaIds", cenario.disciplinas()), 200);
        assertEquals(1800, curso.get("creditos").asInt());
        var docente = enviar(secretaria, HttpMethod.PUT, SECRETARIA + "/professores/" + cenario.professor().registro(),
            Map.of("nome", "Docente revisado", "identificador", "P-" + id(),
                "usuarioId", cenario.professor().conta()), 200);
        assertEquals("Docente revisado", docente.get("nome").asText());
        var atualizado = enviar(secretaria, HttpMethod.PUT, SECRETARIA + "/alunos/" + aluno.registro(),
            Map.of("nome", "Aluno revisado", "registroAcademico", "RA-" + id(), "cursoId", cenario.curso(),
                "usuarioId", aluno.conta()), 200);
        assertEquals("Aluno revisado", atualizado.get("nome").asText());

        var ofertas = enviar(aluno.sessao(), HttpMethod.GET, rotaAluno(cenario) + "/ofertas", null, 200);
        assertEquals(2, ofertas.size());
        var primeira = buscarOferta(ofertas, cenario.ofertas().getFirst());
        assertEquals("Disciplina revisada", primeira.get("nomeDisciplina").asText());
        assertEquals("Docente revisado", primeira.get("professorNome").asText());
        var outro = criar(secretaria, "/semestres", Map.of("codigo", "S-" + id()));
        assertEquals(0, enviar(aluno.sessao(), HttpMethod.GET,
            "/api/aluno/semestres/" + outro + "/ofertas", null, 200).size());
    }

    @Test
    void aplicaLimitesDuplicidadeJanelaEPropriedadeDaMatricula() throws Exception {
        var cenario = cenario(8);
        var aluno = aluno(cenario);
        var outroAluno = aluno(cenario);
        var ofertas = cenario.ofertas();
        relogio.agora = INICIO.minusMillis(1);
        assertEquals("PERIODO_FECHADO", registrar(aluno, cenario, ofertas.subList(0, 1), List.of(), 409).get("codigo").asText());
        relogio.agora = INICIO;

        var inscricao = registrar(aluno, cenario, ofertas.subList(0, 4), ofertas.subList(4, 6), 201);
        assertEquals(6, inscricao.get("matriculas").size());
        assertEquals("EM_ESPERA", inscricao.get("matriculas").get(5).get("situacao").asText());
        assertEquals(0, ocupacao(ofertas.get(5)));
        assertEquals("LIMITE_ESCOLHAS", registrar(aluno, cenario, List.of(ofertas.get(6)), List.of(), 409).get("codigo").asText());
        assertEquals("LIMITE_ESCOLHAS", registrar(aluno, cenario, List.of(), List.of(ofertas.get(7)), 409).get("codigo").asText());
        assertEquals("DISCIPLINA_DUPLICADA",
            registrar(outroAluno, cenario, List.of(ofertas.getFirst()), List.of(ofertas.getFirst()), 409).get("codigo").asText());

        var matricula = inscricao.get("matriculas").get(0).get("id").asText();
        var caminho = rotaAluno(cenario) + "/inscricao/matriculas/" + matricula;
        enviar(outroAluno.sessao(), HttpMethod.DELETE, caminho, null, 404);
        var cancelada = enviar(aluno.sessao(), HttpMethod.DELETE, caminho, null, 200);
        assertEquals("CANCELADA_PELO_ALUNO", cancelada.get("matriculas").get(0).get("situacao").asText());
        assertEquals(0, ocupacao(ofertas.getFirst()));
        enviar(aluno.sessao(), HttpMethod.DELETE, caminho, null, 200);
        assertEquals(0, ocupacao(ofertas.getFirst()));
        relogio.agora = FIM;
        enviar(aluno.sessao(), HttpMethod.DELETE, caminho, null, 409);
        assertEquals(8, enviar(aluno.sessao(), HttpMethod.GET, rotaAluno(cenario) + "/ofertas", null, 200).size());
    }

    @Test
    void reservaUltimaVagaUmaVezEReverteLoteRecusado() throws Exception {
        var cenario = cenario(2);
        var alvo = cenario.ofertas().getFirst();
        var extra = cenario.ofertas().getLast();
        var ocupantes = IntStream.range(0, 59).mapToObj(i -> new Aluno(id(), id(), "Ocupante " + i, id(), cenario.curso())).toList();
        mongo.insert(ocupantes, Aluno.class);
        mongo.insert(ocupantes.stream().map(aluno -> new InscricaoSemestral(id(), aluno.id(), cenario.semestre(),
            List.of(new Matricula(id(), alvo, CategoriaMatricula.PRIMEIRA_OPCAO, 1, SituacaoMatricula.REGISTRADA)),
            INICIO)).toList(), InscricaoSemestral.class);
        mongo.updateFirst(por("_id", alvo), new Update().set("totalMatriculados", 59), OfertaDisciplina.class);
        var primeiro = aluno(cenario);
        var segundo = aluno(cenario);
        var largada = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var envios = List.of(primeiro, segundo).stream().map(aluno -> executor.submit(() -> {
                assertTrue(largada.await(10, TimeUnit.SECONDS));
                return http(aluno.sessao(), HttpMethod.POST, rotaAluno(cenario) + "/inscricao",
                    escolhas(List.of(alvo), List.of())).status();
            })).toList();
            largada.countDown();
            var respostas = new ArrayList<Integer>();
            for (var envio : envios) respostas.add(envio.get(20, TimeUnit.SECONDS));
            assertEquals(List.of(201, 409), respostas.stream().sorted().toList());
        }
        assertEquals(60, ocupacao(alvo));
        assertEquals(60L, mongo.count(por("semestreId", cenario.semestre()), InscricaoSemestral.class));
        var semVaga = aluno(cenario);
        assertEquals("OFERTA_LOTADA", registrar(semVaga, cenario, List.of(extra, alvo), List.of(), 409).get("codigo").asText());
        assertEquals(0, ocupacao(extra));
        enviar(semVaga.sessao(), HttpMethod.GET, rotaAluno(cenario) + "/inscricao", null, 404);
        assertEquals(1L, mongo.count(por("semestreId", cenario.semestre()), NotificacaoCobranca.class));
    }

    @Test
    void fechaComMinimoEPromoveAlternativaUmaVezComAcessoPorVinculo() throws Exception {
        var cenario = cenario(2);
        var ofertaFraca = cenario.ofertas().getFirst();
        var ofertaViavel = cenario.ofertas().getLast();
        var candidato = aluno(cenario);
        registrar(candidato, cenario, List.of(ofertaFraca), List.of(ofertaViavel), 201);
        registrar(aluno(cenario), cenario, List.of(ofertaFraca), List.of(), 201);
        for (int i = 0; i < 3; i++) registrar(aluno(cenario), cenario, List.of(ofertaViavel), List.of(), 201);
        var turma = "/api/professor/turmas/" + ofertaViavel + "/inscritos";
        assertEquals(3, enviar(cenario.professor().sessao(), HttpMethod.GET, turma, null, 200).size());
        var outroProfessor = professor(cenario.secretaria());
        enviar(outroProfessor.sessao(), HttpMethod.GET, turma, null, 404);
        enviar(candidato.sessao(), HttpMethod.GET, turma, null, 403);

        var fechamento = SECRETARIA + "/semestres/" + cenario.semestre() + "/fechamento";
        enviar(cenario.secretaria(), HttpMethod.POST, fechamento, null, 409);
        relogio.agora = FIM;
        var resultado = enviar(cenario.secretaria(), HttpMethod.POST, fechamento, null, 200);
        assertEquals("CANCELADA", buscarOferta(resultado, ofertaFraca).get("situacao").asText());
        assertEquals(2, buscarOferta(resultado, ofertaFraca).get("totalMatriculados").asInt());
        assertEquals("ATIVA", buscarOferta(resultado, ofertaViavel).get("situacao").asText());
        assertEquals(4, buscarOferta(resultado, ofertaViavel).get("totalMatriculados").asInt());
        assertEquals(resultado, enviar(cenario.secretaria(), HttpMethod.POST, fechamento, null, 200));
        var inscricao = enviar(candidato.sessao(), HttpMethod.GET, rotaAluno(cenario) + "/inscricao", null, 200);
        assertEquals("OFERTA_CANCELADA", inscricao.get("matriculas").get(0).get("situacao").asText());
        assertEquals("CONFIRMADA", inscricao.get("matriculas").get(1).get("situacao").asText());
        assertEquals(4, enviar(cenario.professor().sessao(), HttpMethod.GET, turma, null, 200).size());
    }

    @Test
    void repeteNotificacaoComMesmoConteudoERecebimentoUnico() throws Exception {
        var cenario = cenario(2);
        var aluno = aluno(cenario);
        var primeira = cenario.ofertas().getFirst();
        registrar(aluno, cenario, List.of(primeira), List.of(cenario.ofertas().getLast()), 201);
        var tentativas = new CopyOnWriteArrayList<JsonNode>();
        var receptor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        receptor.createContext("/notificacoes/matriculas", troca -> {
            try {
                tentativas.add(json.readTree(troca.getRequestBody()));
                troca.sendResponseHeaders(tentativas.size() == 1 ? 503 : 204, -1);
            } finally {
                troca.close();
            }
        });
        receptor.start();
        try {
            var destino = "http://127.0.0.1:" + receptor.getAddress().getPort() + "/notificacoes/matriculas";
            var entregas = new EntregasCobranca(dados, new CobrancasIntegradas(dados, destino), relogio);
            entregas.processar();
            entregas.processar();
            assertEquals(1, tentativas.size());
            var primeiraTentativa = tentativas.getFirst();
            var id = primeiraTentativa.get("notificacaoId").asText();
            assertEquals(aluno.registro(), primeiraTentativa.get("alunoId").asText());
            assertEquals(cenario.semestre(), primeiraTentativa.get("semestreId").asText());
            assertEquals(json.valueToTree(List.of(primeira)), primeiraTentativa.get("ofertaIds"));
            assertNull(mongo.findById(id, NotificacaoCobranca.class).enviadaEm());

            relogio.agora = INICIO.plusSeconds(30);
            entregas.processar();
            assertEquals(2, tentativas.size());
            assertEquals(primeiraTentativa, tentativas.getLast());
            var entregue = mongo.findById(id, NotificacaoCobranca.class);
            assertNotNull(entregue.enviadaEm());
            assertEquals(2, entregue.tentativas());

            var simulador = new CobrancasIntegradas(dados, "");
            simulador.notificar(entregue);
            simulador.notificar(entregue);
            var filtro = new Document("_id", id);
            var recebimentos = mongo.getCollection("cobrancas_recebidas");
            assertEquals(1L, recebimentos.countDocuments(filtro));
            assertEquals(List.of(primeira), recebimentos.find(filtro).first().getList("ofertaIds", String.class));
        } finally {
            receptor.stop(0);
        }
    }

    private Cenario cenario(int quantidade) throws Exception {
        var secretaria = login(Perfil.SECRETARIA).sessao();
        var disciplinas = new ArrayList<String>();
        for (int i = 0; i < quantidade; i++) {
            disciplinas.add(criar(secretaria, "/disciplinas", Map.of("codigo", "D-" + id(), "nome", "Disciplina " + i)));
        }
        var curso = criar(secretaria, "/cursos", Map.of("nome", "Computação", "creditos", 2000, "disciplinaIds", disciplinas));
        var semestre = criar(secretaria, "/semestres", Map.of("codigo", "S-" + id()));
        var professor = professor(secretaria);
        var curriculo = enviar(secretaria, HttpMethod.PUT, SECRETARIA + "/semestres/" + semestre + "/curriculos/" + curso,
            Map.of("disciplinaIds", disciplinas), 201).get("id").asText();
        var ofertas = new ArrayList<String>();
        for (var disciplina : disciplinas) {
            ofertas.add(criar(secretaria, "/curriculos/" + curriculo + "/ofertas",
                Map.of("disciplinaId", disciplina, "professorId", professor.registro(), "turma", "A")));
        }
        enviar(secretaria, HttpMethod.POST, SECRETARIA + "/curriculos/" + curriculo + "/publicacao", null, 200);
        enviar(secretaria, HttpMethod.PUT, SECRETARIA + "/semestres/" + semestre + "/periodo",
            Map.of("inicio", INICIO.toString(), "fim", FIM.toString()), 200);
        return new Cenario(secretaria, curso, semestre, professor, disciplinas, ofertas);
    }

    private PerfilVinculado professor(MockHttpSession secretaria) throws Exception {
        var professor = login(Perfil.PROFESSOR);
        var registro = criar(secretaria, "/professores",
            Map.of("nome", "Docente", "identificador", id(), "usuarioId", professor.conta()));
        return new PerfilVinculado(professor.conta(), professor.sessao(), registro);
    }

    private PerfilVinculado aluno(Cenario cenario) throws Exception {
        var aluno = login(Perfil.ALUNO);
        var registro = criar(cenario.secretaria(), "/alunos",
            Map.of("nome", "Aluno", "registroAcademico", id(), "usuarioId", aluno.conta(), "cursoId", cenario.curso()));
        return new PerfilVinculado(aluno.conta(), aluno.sessao(), registro);
    }

    private Conta login(Perfil perfil) throws Exception {
        var id = id();
        var login = perfil.name().toLowerCase(java.util.Locale.ROOT) + "-" + id;
        mongo.insert(new Usuario(id, login, senhas.encode(SENHA), perfil));
        var sessao = new MockHttpSession();
        var resposta = enviar(sessao, HttpMethod.POST, "/api/sessao", Map.of("login", login, "senha", SENHA), 200);
        assertEquals(perfil.name(), resposta.get("perfil").asText());
        return new Conta(id, sessao);
    }

    private String criar(MockHttpSession sessao, String rota, Object corpo) throws Exception {
        return enviar(sessao, HttpMethod.POST, SECRETARIA + rota, corpo, 201).get("id").asText();
    }

    private JsonNode registrar(PerfilVinculado aluno, Cenario cenario, List<String> primeiras, List<String> alternativas,
                              int status) throws Exception {
        return enviar(aluno.sessao(), HttpMethod.POST, rotaAluno(cenario) + "/inscricao", escolhas(primeiras, alternativas), status);
    }

    private Map<String, List<String>> escolhas(List<String> primeiras, List<String> alternativas) {
        return Map.of("primeirasOpcoes", primeiras, "alternativas", alternativas);
    }

    private String rotaAluno(Cenario cenario) {
        return "/api/aluno/semestres/" + cenario.semestre();
    }

    private JsonNode buscarOferta(JsonNode ofertas, String id) {
        for (var oferta : ofertas) if (oferta.get("id").asText().equals(id)) return oferta;
        throw new AssertionError("Oferta não encontrada");
    }

    private int ocupacao(String ofertaId) {
        return mongo.findById(ofertaId, OfertaDisciplina.class).totalMatriculados();
    }

    private JsonNode enviar(MockHttpSession sessao, HttpMethod metodo, String rota, Object corpo, int status) throws Exception {
        var resposta = http(sessao, metodo, rota, corpo);
        assertEquals(status, resposta.status(), () -> metodo + " " + rota + " " + resposta.corpo());
        return resposta.corpo();
    }

    private Resposta http(MockHttpSession sessao, HttpMethod metodo, String rota, Object corpo) throws Exception {
        var pedido = request(metodo, rota).session(sessao);
        if (!HttpMethod.GET.equals(metodo)) {
            var csrf = enviar(sessao, HttpMethod.GET, "/api/csrf", null, 200);
            pedido.header(csrf.get("headerName").asText(), csrf.get("token").asText());
        }
        if (corpo != null) pedido.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo));
        var resposta = mvc.perform(pedido).andReturn().getResponse();
        return new Resposta(resposta.getStatus(), json.readTree(resposta.getContentAsByteArray()));
    }

    private static String id() {
        return UUID.randomUUID().toString();
    }

    private record Cenario(MockHttpSession secretaria, String curso, String semestre, PerfilVinculado professor,
                           List<String> disciplinas, List<String> ofertas) {
    }

    private record Conta(String conta, MockHttpSession sessao) {
    }

    private record PerfilVinculado(String conta, MockHttpSession sessao, String registro) {
    }

    private record Resposta(int status, JsonNode corpo) {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Configuracao {

        @Bean
        @Primary
        RelogioTeste relogioDeAceite() {
            return new RelogioTeste();
        }
    }

    static class RelogioTeste extends Clock {

        private volatile Instant agora = INICIO;

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return Clock.fixed(agora, zona);
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }
}
