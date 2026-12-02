package br.edu.matricule.dominio;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("alunos")
public record Aluno(
    @MongoId String id,
    String usuarioId,
    String nome,
    String registroAcademico,
    String cursoId
) {
}
