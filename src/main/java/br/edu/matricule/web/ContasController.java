package br.edu.matricule.web;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import br.edu.matricule.aplicacao.ErroAcademico;
import br.edu.matricule.dominio.Perfil;
import br.edu.matricule.provisionamento.CriacaoContas;

@RestController
public class ContasController {

    private final CriacaoContas contas;

    public ContasController(CriacaoContas contas) {
        this.contas = contas;
    }

    @PostMapping({"/api/cadastro", "/api/secretaria/contas"})
    public ResponseEntity<Conta> registrar(@RequestBody NovaConta entrada) {
        try {
            var perfil = entrada.perfil() == null ? Perfil.ALUNO : entrada.perfil();
            var usuario = contas.criar(entrada.login(), entrada.senha(), perfil);
            return ResponseEntity.status(201).body(new Conta(usuario.id(), usuario.login(), usuario.perfil()));
        } catch (IllegalArgumentException erro) {
            throw ErroAcademico.invalido(erro.getMessage());
        } catch (DuplicateKeyException erro) {
            throw ErroAcademico.conflito("CONTA_DUPLICADA", "Já existe uma conta com esse usuário.");
        }
    }

    public record NovaConta(String login, String senha, Perfil perfil) {
    }

    public record Conta(String id, String login, Perfil perfil) {
    }
}
