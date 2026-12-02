package br.edu.matricule.aplicacao;

import java.util.Optional;

import br.edu.matricule.dominio.Perfil;

public interface Autenticacao {

    Optional<Identidade> autenticar(String login, String senha);

    record Identidade(String usuarioId, Perfil perfil) {
    }
}
