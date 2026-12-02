package br.edu.matricule.cobranca;

import java.time.Duration;
import java.util.List;

import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import br.edu.matricule.aplicacao.SistemaCobrancas;
import br.edu.matricule.dominio.NotificacaoCobranca;
import br.edu.matricule.persistencia.DadosAcademicos;

import static br.edu.matricule.persistencia.DadosAcademicos.por;

@Component
public class CobrancasIntegradas implements SistemaCobrancas {

    private final DadosAcademicos dados;
    private final String destino;
    private final RestClient cliente;

    public CobrancasIntegradas(DadosAcademicos dados, @Value("${matricule.cobranca.url:}") String destino) {
        this.dados = dados;
        this.destino = destino;
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(5));
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        this.cliente = RestClient.builder().requestFactory(fabrica).build();
    }

    @Override
    public void notificar(NotificacaoCobranca notificacao) {
        var corpo = new SolicitarCobranca(notificacao.id(), notificacao.inscricaoId(), notificacao.alunoId(),
            notificacao.semestreId(), notificacao.ofertaIds());
        if (destino.isBlank()) {
            var recebimento = new Update().setOnInsert("inscricaoId", corpo.inscricaoId())
                .setOnInsert("alunoId", corpo.alunoId()).setOnInsert("semestreId", corpo.semestreId())
                .setOnInsert("ofertaIds", corpo.ofertaIds());
            dados.mongo().upsert(por("_id", corpo.notificacaoId()), recebimento, Document.class, "cobrancas_recebidas");
            return;
        }
        var resposta = cliente.post().uri(destino).contentType(MediaType.APPLICATION_JSON).body(corpo)
            .retrieve().toBodilessEntity();
        if (!resposta.getStatusCode().is2xxSuccessful()) {
            throw new IllegalStateException("O receptor de cobrança não confirmou o recebimento.");
        }
    }

    public record SolicitarCobranca(String notificacaoId, String inscricaoId, String alunoId,
                                   String semestreId, List<String> ofertaIds) {
    }
}
