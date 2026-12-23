package br.com.fiap.oficina.adapter.in.notificacao;

import br.com.fiap.oficina.application.notificacao.EventoNotificacaoDaOS;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import java.security.Principal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NotificacoesSseControllerTest {
    private final UUID clienteAna = UUID.randomUUID();
    private final UUID clienteBia = UUID.randomUUID();
    private final GestaoContas contas = mock(GestaoContas.class);
    private final GerenciadorDeTeste controlador = new GerenciadorDeTeste();
    private final NotificacoesSseController endpoint = new NotificacoesSseController(contas, controlador);
    private TransactionTemplate transacoes;

    @BeforeEach
    void preparar() {
        JdbcDataSource fonte = new JdbcDataSource();
        fonte.setURL("jdbc:h2:mem:notificacoes_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        PlatformTransactionManager gerenciador = new DataSourceTransactionManager(fonte);
        transacoes = new TransactionTemplate(gerenciador);
        when(contas.clienteIdVinculado("ana")).thenReturn(Optional.of(clienteAna));
        when(contas.clienteIdVinculado("bia")).thenReturn(Optional.of(clienteBia));
    }

    @Test
    void enviaSomenteAClientesInscritosEReuneEventosDeVariasOrdensDepoisDoCommit() {
        SseEmitter emissorAna = endpoint.acompanhar(principal("ana"));
        SseEmitter emissorBia = endpoint.acompanhar(principal("bia"));
        UUID primeiraOrdem = UUID.randomUUID();
        UUID segundaOrdem = UUID.randomUUID();

        transacoes.executeWithoutResult(status -> {
            controlador.publicarAposConfirmacao(clienteAna, evento(primeiraOrdem));
            controlador.publicarAposConfirmacao(clienteAna, evento(segundaOrdem));
            assertTrue(controlador.eventos(emissorAna).isEmpty());
            assertTrue(controlador.eventos(emissorBia).isEmpty());
        });

        assertEquals(List.of(primeiraOrdem, segundaOrdem), controlador.eventos(emissorAna).stream()
                .map(EventoNotificacaoDaOS::ordemId).toList());
        assertTrue(controlador.eventos(emissorBia).isEmpty());
    }

    @Test
    void descartaEventosQuandoATransacaoSofreRollback() {
        SseEmitter emissorAna = endpoint.acompanhar(principal("ana"));
        transacoes.executeWithoutResult(status -> {
            controlador.publicarAposConfirmacao(clienteAna, evento(UUID.randomUUID()));
            status.setRollbackOnly();
        });
        assertTrue(controlador.eventos(emissorAna).isEmpty());
    }

    @Test
    void conexaoNovaRecebeSomenteEventosPosterioresASuaAbertura() {
        UUID ordem = UUID.randomUUID();
        transacoes.executeWithoutResult(status -> controlador.publicarAposConfirmacao(clienteAna, evento(ordem)));
        SseEmitter emissor = endpoint.acompanhar(principal("ana"));
        assertTrue(controlador.eventos(emissor).isEmpty());

        EventoNotificacaoDaOS novoEvento = evento(UUID.randomUUID());
        transacoes.executeWithoutResult(status -> controlador.publicarAposConfirmacao(clienteAna, novoEvento));

        assertEquals(List.of(novoEvento), controlador.eventos(emissor));
        assertFalse(controlador.eventos(emissor).stream().anyMatch(item -> item.ordemId().equals(ordem)));
    }

    @Test
    void recusaPublicacaoForaDeUmaTransacao() {
        assertThrows(IllegalStateException.class,
                () -> controlador.publicarAposConfirmacao(clienteAna, evento(UUID.randomUUID())));
    }

    private Principal principal(String nome) {
        return () -> nome;
    }

    private EventoNotificacaoDaOS evento(UUID ordemId) {
        return new EventoNotificacaoDaOS(ordemId, null, EventoNotificacaoDaOS.Tipo.STATUS_DA_ORDEM_ALTERADO,
                br.com.fiap.oficina.domain.OrdemDeServico.Status.EM_DIAGNOSTICO, null, null, null);
    }

    private static final class GerenciadorDeTeste extends GerenciadorDeNotificacoesSse {
        private final Map<SseEmitter, List<EventoNotificacaoDaOS>> entregues = new HashMap<>();

        @Override
        protected void enviar(SseEmitter emissor, EventoNotificacaoDaOS evento) {
            entregues.computeIfAbsent(emissor, ignorado -> new ArrayList<>()).add(evento);
        }

        private List<EventoNotificacaoDaOS> eventos(SseEmitter emissor) {
            return entregues.getOrDefault(emissor, List.of());
        }
    }
}
