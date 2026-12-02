package br.edu.matricule.dominio;

import java.time.Instant;
import java.util.List;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("notificacoes_cobranca")
public record NotificacaoCobranca(
    @MongoId String id,
    String inscricaoId,
    String alunoId,
    String semestreId,
    List<String> ofertaIds,
    int tentativas,
    Instant enviadaEm
) {
}
