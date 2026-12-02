package br.edu.matricule.cobranca;

import java.time.Clock;
import java.time.temporal.ChronoUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import br.edu.matricule.aplicacao.SistemaCobrancas;
import br.edu.matricule.dominio.NotificacaoCobranca;
import br.edu.matricule.persistencia.DadosAcademicos;

import static br.edu.matricule.persistencia.DadosAcademicos.por;

@Component
public class EntregasCobranca {

    private static final Logger LOG = LoggerFactory.getLogger(EntregasCobranca.class);
    private final DadosAcademicos dados;
    private final SistemaCobrancas cobrancas;
    private final Clock relogio;

    public EntregasCobranca(DadosAcademicos dados, SistemaCobrancas cobrancas, Clock relogio) {
        this.dados = dados;
        this.cobrancas = cobrancas;
        this.relogio = relogio;
    }

    public void processar() {
        dados.prepararIndices();
        for (int i = 0; i < 25; i++) {
            var agora = relogio.instant().truncatedTo(ChronoUnit.MILLIS);
            var reserva = agora.plusSeconds(30);
            var filtro = por("enviadaEm", null).addCriteria(new Criteria().orOperator(
                Criteria.where("proximaTentativaEm").is(null), Criteria.where("proximaTentativaEm").lte(agora)))
                .with(Sort.by("proximaTentativaEm", "_id"));
            var notificacao = dados.mongo().findAndModify(filtro,
                new Update().set("proximaTentativaEm", reserva).inc("tentativas", 1),
                FindAndModifyOptions.options().returnNew(true), NotificacaoCobranca.class);
            if (notificacao == null) return;
            try {
                cobrancas.notificar(notificacao);
                var reservada = por("_id", notificacao.id()).addCriteria(Criteria.where("proximaTentativaEm").is(reserva));
                dados.mongo().updateFirst(reservada, new Update().set("enviadaEm", relogio.instant()), NotificacaoCobranca.class);
            } catch (RuntimeException erro) {
                LOG.warn("Notificação de cobrança {} segue pendente.", notificacao.id());
            }
        }
    }
}
