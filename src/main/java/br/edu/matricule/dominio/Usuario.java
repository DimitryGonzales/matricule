package br.edu.matricule.dominio;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("usuarios")
public record Usuario(
    @MongoId String id,
    String login,
    String senhaHash,
    Perfil perfil
) {
}
