package br.edu.matricule.web;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.edu.matricule.dominio.Perfil;
import br.edu.matricule.dominio.Usuario;
import br.edu.matricule.persistencia.RepositorioUsuarios;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "spring.mongodb.uri=mongodb://127.0.0.1:27017/?serverSelectionTimeoutMS=1000",
    "logging.level.org.mongodb.driver=OFF",
    "matricule.rotinas.ativas=false"
})
@AutoConfigureMockMvc
class SessaoControllerTest {

    private static final String SENHA = "senha-de-teste-2027";
    private static final Map<Perfil, String> ROTAS = Map.of(
        Perfil.ALUNO, "/api/aluno/rota-inexistente",
        Perfil.PROFESSOR, "/api/professor/rota-inexistente",
        Perfil.SECRETARIA, "/api/secretaria/rota-inexistente"
    );

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Autowired
    PasswordEncoder senhas;

    @MockitoBean
    RepositorioUsuarios usuarios;

    @ParameterizedTest
    @EnumSource(Perfil.class)
    void criaSessaoEImpedeAcessoDeOutroPerfil(Perfil perfil) throws Exception {
        var conta = new Usuario("u-1", "marina", senhas.encode(SENHA), perfil);
        when(usuarios.findByLogin("marina")).thenReturn(Optional.of(conta));

        var csrf = prepararCsrf();
        var idAnonimo = csrf.sessao().getId();
        var resultado = mvc.perform(post("/api/sessao").session(csrf.sessao())
                .with(pedido -> {
                    pedido.setRequestedSessionId(idAnonimo);
                    pedido.setRequestedSessionIdValid(true);
                    return pedido;
                })
                .header(csrf.cabecalho(), csrf.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(credenciais(" Marina ", SENHA)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.usuarioId").value(conta.id()))
            .andExpect(jsonPath("$.perfil").value(perfil.name()))
            .andExpect(jsonPath("$.senhaHash").doesNotExist())
            .andReturn();
        var sessao = (MockHttpSession) resultado.getRequest().getSession(false);
        assertNotEquals(idAnonimo, sessao.getId());

        mvc.perform(get("/api/sessao").session(sessao))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.perfil").value(perfil.name()));

        for (var rota : ROTAS.entrySet()) {
            if (rota.getKey() == perfil) {
                mvc.perform(get(rota.getValue()).session(sessao)).andExpect(status().isNotFound());
            } else {
                mvc.perform(get(rota.getValue()).session(sessao))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
            }
        }

        mvc.perform(delete("/api/sessao").session(sessao).header(csrf.cabecalho(), csrf.token()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.codigo").value("CSRF_INVALIDO"));
        var novoCsrf = prepararCsrf(sessao);
        mvc.perform(delete("/api/sessao").session(sessao).header(novoCsrf.cabecalho(), novoCsrf.token()))
            .andExpect(status().isNoContent())
            .andExpect(cookie().maxAge("JSESSIONID", 0));
        mvc.perform(get("/api/sessao").session(sessao))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.codigo").value("SESSAO_NECESSARIA"));
    }

    @Test
    void exigeCsrfERecusaAcessoAnonimo() throws Exception {
        mvc.perform(post("/api/sessao").contentType(MediaType.APPLICATION_JSON)
                .content(credenciais("marina", SENHA)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.codigo").value("CSRF_INVALIDO"));
        mvc.perform(get(ROTAS.get(Perfil.ALUNO)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.codigo").value("SESSAO_NECESSARIA"));
        verifyNoInteractions(usuarios);
    }

    @Test
    void recusaSenhaIncorretaEUsuarioDesconhecidoComAMesmaResposta() throws Exception {
        when(usuarios.findByLogin("marina")).thenReturn(Optional.of(
            new Usuario("u-1", "marina", senhas.encode(SENHA), Perfil.ALUNO)
        ));
        var csrf = prepararCsrf();
        for (var login : new String[] {"marina", "desconhecido"}) {
            mvc.perform(post("/api/sessao").session(csrf.sessao()).header(csrf.cabecalho(), csrf.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(credenciais(login, "senha-incorreta")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIAIS_INVALIDAS"))
                .andExpect(jsonPath("$.detail").value("Usuário ou senha incorretos."));
        }
        mvc.perform(get("/api/sessao").session(csrf.sessao())).andExpect(status().isUnauthorized());
    }

    @Test
    void trataCamposInvalidosEIndisponibilidadeSemExporODetalheDoBanco() throws Exception {
        var csrf = prepararCsrf();
        mvc.perform(post("/api/sessao").session(csrf.sessao()).header(csrf.cabecalho(), csrf.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(credenciais("", "")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.codigo").value("CREDENCIAIS_INCOMPLETAS"));
        when(usuarios.findByLogin("marina")).thenThrow(new DataAccessResourceFailureException("erro interno"));
        mvc.perform(post("/api/sessao").session(csrf.sessao()).header(csrf.cabecalho(), csrf.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(credenciais("marina", SENHA)))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.codigo").value("AUTENTICACAO_INDISPONIVEL"))
            .andExpect(jsonPath("$.detail").value("Não foi possível validar o acesso. Tente novamente."));
    }

    @ParameterizedTest
    @EnumSource(Perfil.class)
    void cadastroPublicoValidaSenhaEmTodosOsPerfis(Perfil perfil) throws Exception {
        var csrf = prepararCsrf();
        mvc.perform(post("/api/cadastro").session(csrf.sessao()).header(csrf.cabecalho(), csrf.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("login", "marina", "senha", "curta", "perfil", perfil))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
        verifyNoInteractions(usuarios);
    }

    @Test
    void portalESaudePublicosMantemApiProtegida() throws Exception {
        for (var rota : new String[] {"/", "/login", "/cadastro", "/aluno", "/professor", "/secretaria"}) {
            mvc.perform(get(rota))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
        }
        mvc.perform(get("/health")).andExpect(status().isOk());
        mvc.perform(get("/api/secretaria/cursos")).andExpect(status().isUnauthorized());
    }

    private Csrf prepararCsrf() throws Exception {
        return prepararCsrf(new MockHttpSession());
    }

    private Csrf prepararCsrf(MockHttpSession sessao) throws Exception {
        var resultado = mvc.perform(get("/api/csrf").session(sessao)).andExpect(status().isOk()).andReturn();
        var corpo = json.readTree(resultado.getResponse().getContentAsByteArray());
        return new Csrf(sessao, corpo.get("headerName").asText(), corpo.get("token").asText());
    }

    private String credenciais(String login, String senha) {
        return json.writeValueAsString(Map.of("login", login, "senha", senha));
    }

    private record Csrf(MockHttpSession sessao, String cabecalho, String token) {
    }
}
