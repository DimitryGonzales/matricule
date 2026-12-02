package br.edu.matricule.dominio;

import java.time.Instant;
import java.util.List;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("inscricoes_semestrais")
public record InscricaoSemestral(
    @MongoId String id,
    String alunoId,
    String semestreId,
    List<Matricula> matriculas,
    Instant criadaEm
) {
}
