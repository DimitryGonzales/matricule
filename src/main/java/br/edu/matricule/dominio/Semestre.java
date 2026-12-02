package br.edu.matricule.dominio;

import java.time.Instant;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("semestres")
public record Semestre(
    @MongoId String id,
    String codigo,
    PeriodoMatricula periodoMatricula,
    Instant consolidadoEm
) {
}
