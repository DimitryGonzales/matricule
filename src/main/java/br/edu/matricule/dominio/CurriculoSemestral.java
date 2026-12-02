package br.edu.matricule.dominio;

import java.util.List;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("curriculos_semestrais")
public record CurriculoSemestral(
    @MongoId String id,
    String cursoId,
    String semestreId,
    List<String> disciplinaIds
) {
}
