package br.edu.matricule.web;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import br.edu.matricule.aplicacao.ErroAcademico;
import tools.jackson.core.JacksonException;

@RestControllerAdvice(assignableTypes = {SecretariaController.class, PortalAcademicoController.class, ContasController.class})
public class ErrosAcademicos {

    @ExceptionHandler(ErroAcademico.class)
    public ResponseEntity<ProblemaApi.Corpo> regra(ErroAcademico erro) {
        return responder(erro.status(), erro.codigo(), erro.getMessage());
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ProblemaApi.Corpo> duplicado() {
        return responder(409, "CADASTRO_DUPLICADO", "Já existe um cadastro com esses dados.");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, JacksonException.class,
        MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ProblemaApi.Corpo> dadosInvalidos() {
        return responder(400, "DADOS_INVALIDOS", "Confira os campos e o formato dos dados.");
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    public ResponseEntity<ProblemaApi.Corpo> indisponivel() {
        return responder(503, "PERSISTENCIA_INDISPONIVEL", "Não foi possível acessar o banco agora. Tente novamente.");
    }

    private ResponseEntity<ProblemaApi.Corpo> responder(int status, String codigo, String detalhe) {
        var titulo = switch (status) {
            case 400 -> "Dados inválidos";
            case 404 -> "Recurso indisponível";
            case 409 -> "Conflito";
            default -> "Serviço indisponível";
        };
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(new ProblemaApi.Corpo(status, titulo, detalhe, codigo));
    }
}
