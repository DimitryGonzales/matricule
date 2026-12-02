package br.edu.matricule.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import tools.jackson.databind.ObjectMapper;

public enum ProblemaApi {

    REQUISICAO_INVALIDA(HttpStatus.BAD_REQUEST, "Requisição inválida", "Envie um objeto JSON com usuário e senha."),
    CREDENCIAIS_INCOMPLETAS(HttpStatus.BAD_REQUEST, "Confira os campos", "Informe um usuário e uma senha válidos."),
    CREDENCIAIS_INVALIDAS(HttpStatus.UNAUTHORIZED, "Falha no login", "Usuário ou senha incorretos."),
    SESSAO_NECESSARIA(HttpStatus.UNAUTHORIZED, "Sessão necessária", "Entre para acessar esta área."),
    ACESSO_NEGADO(HttpStatus.FORBIDDEN, "Acesso negado", "Seu perfil não tem acesso a esta operação."),
    CSRF_INVALIDO(HttpStatus.FORBIDDEN, "Validação da sessão", "Atualize o formulário e tente novamente."),
    AUTENTICACAO_INDISPONIVEL(
        HttpStatus.SERVICE_UNAVAILABLE, "Login indisponível", "Não foi possível validar o acesso. Tente novamente."
    );

    private final HttpStatus status;
    private final String titulo;
    private final String detalhe;

    ProblemaApi(HttpStatus status, String titulo, String detalhe) {
        this.status = status;
        this.titulo = titulo;
        this.detalhe = detalhe;
    }

    public ResponseEntity<Corpo> responder() {
        return ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(corpo());
    }

    public void escrever(HttpServletResponse resposta, ObjectMapper json) throws IOException {
        resposta.setStatus(status.value());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        resposta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        json.writeValue(resposta.getOutputStream(), corpo());
    }

    private Corpo corpo() {
        return new Corpo(status.value(), titulo, detalhe, name());
    }

    public record Corpo(int status, String title, String detail, String codigo) {
    }
}
