package br.edu.matricule.aplicacao;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.edu.matricule.cobranca.EntregasCobranca;
import br.edu.matricule.dominio.Semestre;
import br.edu.matricule.persistencia.DadosAcademicos;

import static br.edu.matricule.persistencia.DadosAcademicos.por;

@Component
@EnableScheduling
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(name = "matricule.rotinas.ativas", havingValue = "true", matchIfMissing = true)
class RotinasAcademicas {

    private static final Logger LOG = LoggerFactory.getLogger(RotinasAcademicas.class);
    private final DadosAcademicos dados;
    private final FechamentoMatriculas fechamento;
    private final EntregasCobranca entregas;
    private final Clock relogio;

    RotinasAcademicas(DadosAcademicos dados, FechamentoMatriculas fechamento, EntregasCobranca entregas, Clock relogio) {
        this.dados = dados;
        this.fechamento = fechamento;
        this.entregas = entregas;
        this.relogio = relogio;
    }

    @Scheduled(initialDelay = 15_000, fixedDelay = 15_000)
    void fecharSemestres() {
        try {
            var vencidos = por("consolidadoEm", null).addCriteria(Criteria.where("periodoMatricula.fim").lte(relogio.instant()));
            for (var semestre : dados.mongo().find(vencidos, Semestre.class)) {
                try {
                    fechamento.consolidar(semestre.id());
                } catch (RuntimeException erro) {
                    LOG.warn("O fechamento do semestre {} será tentado novamente.", semestre.id());
                }
            }
        } catch (RuntimeException erro) {
            LOG.warn("Não foi possível consultar semestres para fechamento.");
        }
    }

    @Scheduled(initialDelay = 10_000, fixedDelay = 10_000)
    void enviarCobrancas() {
        try {
            entregas.processar();
        } catch (RuntimeException erro) {
            LOG.warn("Não foi possível processar as notificações de cobrança.");
        }
    }
}
