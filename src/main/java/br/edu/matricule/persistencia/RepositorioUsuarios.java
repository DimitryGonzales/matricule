package br.edu.matricule.persistencia;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.edu.matricule.dominio.Usuario;

public interface RepositorioUsuarios extends MongoRepository<Usuario, String> {

    Optional<Usuario> findByLogin(String login);
}
