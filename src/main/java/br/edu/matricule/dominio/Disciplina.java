package br.edu.matricule.dominio;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("disciplinas")
public record Disciplina(
    @MongoId String id,
    String codigo,
    String nome
) {
}
