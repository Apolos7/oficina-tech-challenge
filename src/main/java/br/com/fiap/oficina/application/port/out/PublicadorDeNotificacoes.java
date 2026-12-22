package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.application.notificacao.EventoNotificacaoDaOS;
import java.util.UUID;

public interface PublicadorDeNotificacoes {
    void publicarAposConfirmacao(UUID clienteId, EventoNotificacaoDaOS evento);
}
