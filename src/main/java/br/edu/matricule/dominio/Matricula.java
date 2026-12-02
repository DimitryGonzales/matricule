package br.edu.matricule.dominio;

public record Matricula(
    String id,
    String ofertaId,
    CategoriaMatricula categoria,
    int ordemPreferencia,
    SituacaoMatricula situacao
) {
}
