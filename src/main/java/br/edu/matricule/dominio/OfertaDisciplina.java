package br.edu.matricule.dominio;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("ofertas")
public record OfertaDisciplina(
    @MongoId String id,
    String curriculoId,
    String disciplinaId,
    String professorId,
    String turma,
    int totalMatriculados,
    SituacaoOferta situacao
) {
}
