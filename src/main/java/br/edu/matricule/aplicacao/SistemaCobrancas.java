package br.edu.matricule.aplicacao;

import br.edu.matricule.dominio.NotificacaoCobranca;

public interface SistemaCobrancas {

    void notificar(NotificacaoCobranca notificacao);
}
