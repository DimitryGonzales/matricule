package br.edu.matricule.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.edu.matricule.aplicacao.Autenticacao;
import br.edu.matricule.aplicacao.Autenticacao.Identidade;

@RestController
@RequestMapping("/api")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SessaoController {

    private final Autenticacao autenticacao;
    private final SecurityContextRepository sessoes;
    private final SessionAuthenticationStrategy renovarSessao;
    private final SecurityContextLogoutHandler encerrarSessao = new SecurityContextLogoutHandler();
    private final CookieClearingLogoutHandler limparCookie = new CookieClearingLogoutHandler("JSESSIONID");

    public SessaoController(
        Autenticacao autenticacao,
        SecurityContextRepository sessoes,
        SessionAuthenticationStrategy renovarSessao
    ) {
        this.autenticacao = autenticacao;
        this.sessoes = sessoes;
        this.renovarSessao = renovarSessao;
        this.encerrarSessao.setSecurityContextRepository(sessoes);
    }

    @GetMapping("/csrf")
    public TokenCsrf csrf(CsrfToken token) {
        return new TokenCsrf(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/sessao")
    public ResponseEntity<?> entrar(
        @RequestBody Credenciais credenciais,
        HttpServletRequest pedido,
        HttpServletResponse resposta
    ) {
        if (credenciais.login() == null || credenciais.login().isBlank() || credenciais.login().length() > 100
            || credenciais.senha() == null || credenciais.senha().isBlank() || credenciais.senha().length() > 256) {
            return ProblemaApi.CREDENCIAIS_INCOMPLETAS.responder();
        }

        var identidade = autenticacao.autenticar(credenciais.login(), credenciais.senha());
        if (identidade.isEmpty()) {
            return ProblemaApi.CREDENCIAIS_INVALIDAS.responder();
        }

        var usuario = identidade.get();
        var acesso = UsernamePasswordAuthenticationToken.authenticated(
            usuario, null, AuthorityUtils.createAuthorityList("ROLE_" + usuario.perfil().name())
        );
        renovarSessao.onAuthentication(acesso, pedido, resposta);

        var estrategia = SecurityContextHolder.getContextHolderStrategy();
        var contexto = estrategia.createEmptyContext();
        contexto.setAuthentication(acesso);
        estrategia.setContext(contexto);
        sessoes.saveContext(contexto, pedido, resposta);
        return ResponseEntity.ok(usuario);
    }

    @GetMapping("/sessao")
    public Identidade consultar(@AuthenticationPrincipal Identidade identidade) {
        return identidade;
    }

    @DeleteMapping("/sessao")
    public ResponseEntity<Void> sair(HttpServletRequest pedido, HttpServletResponse resposta) {
        var acesso = SecurityContextHolder.getContext().getAuthentication();
        encerrarSessao.logout(pedido, resposta, acesso);
        limparCookie.logout(pedido, resposta, acesso);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemaApi.Corpo> jsonInvalido() {
        return ProblemaApi.REQUISICAO_INVALIDA.responder();
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ProblemaApi.Corpo> bancoIndisponivel() {
        return ProblemaApi.AUTENTICACAO_INDISPONIVEL.responder();
    }

    public record Credenciais(String login, String senha) {
    }

    public record TokenCsrf(String headerName, String token) {
    }
}
