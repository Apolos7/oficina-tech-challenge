package br.com.fiap.oficina.adapter.in.notificacao;

import br.com.fiap.oficina.application.notificacao.EventoNotificacaoDaOS;
import br.com.fiap.oficina.application.port.out.PublicadorDeNotificacoes;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
public class GerenciadorDeNotificacoesSse implements PublicadorDeNotificacoes {
    private final ConcurrentMap<UUID, CopyOnWriteArrayList<SseEmitter>> conexoes = new ConcurrentHashMap<>();

    SseEmitter inscrever(UUID clienteId) {
        SseEmitter emissor = new SseEmitter(0L);
        conexoes.computeIfAbsent(clienteId, ignorado -> new CopyOnWriteArrayList<>()).add(emissor);
        emissor.onCompletion(() -> remover(clienteId, emissor));
        emissor.onTimeout(() -> remover(clienteId, emissor));
        emissor.onError(erro -> remover(clienteId, emissor));
        try {
            emissor.send(SseEmitter.event().comment("conectado"));
        } catch (IOException | RuntimeException erro) {
            remover(clienteId, emissor);
            throw new IllegalStateException("Não foi possível iniciar o fluxo de notificações", erro);
        }
        return emissor;
    }

    @Scheduled(fixedRateString = "${notificacoes.sse.intervalo-sinal-de-vida-ms:15000}")
    void enviarSinaisDeVida() {
        conexoes.forEach((clienteId, emissores) -> emissores.forEach(emissor -> {
            try {
                emissor.send(SseEmitter.event().comment("sinal-de-vida"));
            } catch (IOException | RuntimeException erro) {
                remover(clienteId, emissor);
            }
        }));
    }

    @Override
    public void publicarAposConfirmacao(UUID clienteId, EventoNotificacaoDaOS evento) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Notificações exigem uma transação ativa");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                emitir(clienteId, evento);
            }
        });
    }

    private void emitir(UUID clienteId, EventoNotificacaoDaOS evento) {
        CopyOnWriteArrayList<SseEmitter> emissores = conexoes.get(clienteId);
        if (emissores == null) return;
        for (SseEmitter emissor : emissores) {
            try {
                enviar(emissor, evento);
            } catch (IOException | RuntimeException erro) {
                remover(clienteId, emissor);
            }
        }
    }

    protected void enviar(SseEmitter emissor, EventoNotificacaoDaOS evento) throws IOException {
        emissor.send(SseEmitter.event().name(evento.tipo().name()).data(evento, MediaType.APPLICATION_JSON));
    }

    private void remover(UUID clienteId, SseEmitter emissor) {
        conexoes.computeIfPresent(clienteId, (id, emissores) -> {
            emissores.remove(emissor);
            return emissores.isEmpty() ? null : emissores;
        });
    }
}
