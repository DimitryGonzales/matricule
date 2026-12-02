package br.edu.matricule.dominio;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("professores")
public record Professor(
    @MongoId String id,
    String usuarioId,
    String nome,
    String identificador
) {
}
