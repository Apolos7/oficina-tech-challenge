package br.com.fiap.oficina.application.ordemservico;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import br.com.fiap.oficina.application.port.out.RepositorioPriorizacao;
import br.com.fiap.oficina.application.port.out.PublicadorDeNotificacoes;
import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.ItemDoServico;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.Servico;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GestaoOrdensDeServicoCoordenacaoTest {
    private final RepositorioOrdensDeServico ordens = mock(RepositorioOrdensDeServico.class);
    private final RepositorioClientes clientes = mock(RepositorioClientes.class);
    private final RepositorioItensEstoque estoque = mock(RepositorioItensEstoque.class);
    private final RepositorioServicos servicos = mock(RepositorioServicos.class);
    private final GestaoItensDaOrdemDeServico itens = mock(GestaoItensDaOrdemDeServico.class);
    private final RepositorioPriorizacao priorizacao = mock(RepositorioPriorizacao.class);
    private final PublicacaoDeNotificacoesDaOrdem notificacoes =
            new PublicacaoDeNotificacoesDaOrdem(mock(PublicadorDeNotificacoes.class));
    private final AtomicReference<OrdemDeServico> persistida = new AtomicReference<>();
    private final GestaoOrdensDeServicoCoordenacao gestao =
            new GestaoOrdensDeServicoCoordenacao(ordens, clientes, servicos, estoque, itens, notificacoes,
                    Clock.fixed(Instant.parse("2026-12-21T12:00:00Z"), ZoneOffset.UTC), priorizacao);
    private final Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
    private final UUID veiculoId = cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 2020).id();
    private final Servico servico = new Servico("Revisão", new BigDecimal("150.00"));

    @BeforeEach
    void preparar() {
        when(clientes.buscarPorId(cliente.id())).thenReturn(Optional.of(cliente));
        when(servicos.buscarPorId(servico.id())).thenReturn(Optional.of(servico));
        when(ordens.buscarParaAtualizacao(any())).thenAnswer(invocacao -> Optional.ofNullable(persistida.get()));
        doAnswer(invocacao -> {
            persistida.set(invocacao.getArgument(0));
            return null;
        }).when(ordens).salvar(any());
    }

    @Test
    void recebeOSComVeiculoDoClienteESnapshotAtualDoServico() {
        UUID ordemId = gestao.receber(cliente.id(), veiculoId, List.of(servico.id()));

        OrdemDeServico ordem = persistida.get();
        assertEquals(ordemId, ordem.id());
        assertEquals(OrdemDeServico.Status.RECEBIDA, ordem.status());
        assertEquals(cliente.id(), ordem.clienteId());
        assertEquals(veiculoId, ordem.veiculoId());
        assertEquals("Revisão", ordem.servicos().getFirst().descricao());
        assertEquals(new BigDecimal("150.00"), ordem.servicos().getFirst().precoAplicado());
        assertThrows(IllegalArgumentException.class, () -> gestao.receber(cliente.id(), UUID.randomUUID(), List.of(servico.id())));
        assertThrows(IllegalArgumentException.class, () -> gestao.receber(cliente.id(), veiculoId, List.of()));
    }

    @Test
    void coordenaCicloDoOrcamentoExecucaoEEntrega() {
        UUID ordemId = gestao.receber(cliente.id(), veiculoId, List.of(servico.id()));
        UUID servicoDaOsId = persistida.get().servicos().getFirst().id();

        gestao.iniciarDiagnostico(ordemId);
        DadosOrcamentoDaOS orcamento = gestao.enviarOrcamento(ordemId);
        assertEquals(new BigDecimal("150.00"), orcamento.valorPendente());
        gestao.aprovarOrcamento(ordemId);
        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, persistida.get().status());
        gestao.iniciarExecucao(ordemId);
        gestao.iniciarExecucaoServico(ordemId, servicoDaOsId);
        gestao.concluirServico(ordemId, servicoDaOsId);
        assertEquals(Instant.parse("2026-12-21T12:00:00Z"), persistida.get().servicos().getFirst().iniciadoEm());
        assertEquals(Instant.parse("2026-12-21T12:00:00Z"), persistida.get().servicos().getFirst().concluidoEm());
        gestao.finalizarExecucao(ordemId);
        assertThrows(IllegalArgumentException.class,
                () -> gestao.registrarEntrega(ordemId, ordemId, UUID.randomUUID()));
        gestao.registrarEntrega(ordemId, ordemId, cliente.id());

        assertEquals(OrdemDeServico.Status.ENTREGUE, persistida.get().status());
    }

    @Test
    void registraConsumoDoItemReservadoSemAlterarSaldoDoEstoque() {
        UUID ordemId = gestao.receber(cliente.id(), veiculoId, List.of(servico.id()));
        UUID servicoDaOsId = persistida.get().servicos().getFirst().id();
        UUID itemEstoqueId = UUID.randomUUID();
        ItemEstoque itemEstoque = ItemEstoque.restaurar(itemEstoqueId, "Filtro", ItemEstoque.Tipo.PECA,
                0, List.of(), List.of());
        when(estoque.buscarParaAtualizacao(itemEstoqueId)).thenReturn(Optional.of(itemEstoque));
        gestao.iniciarDiagnostico(ordemId);
        var item = persistida.get().adicionarItem(servicoDaOsId, itemEstoqueId, 1, BigDecimal.ONE);
        persistida.get().registrarItemReservado(servicoDaOsId, item.id());
        persistida.get().gerarOrcamento();
        persistida.get().aprovarOrcamento();
        persistida.get().iniciarExecucao();
        persistida.get().iniciarExecucaoServico(servicoDaOsId, Instant.now());

        gestao.registrarConsumoItem(ordemId, servicoDaOsId, item.id());

        assertEquals(ItemDoServico.Status.UTILIZADO,
                persistida.get().servicos().getFirst().itens().getFirst().status());
        assertEquals(0, itemEstoque.quantidadeDisponivel());
        verify(estoque).salvar(itemEstoque);
    }

    @Test
    void encaminhaRejeicaoEEncerramentoParaCoordenacaoTransacionalDoEstoque() {
        UUID ordemId = gestao.receber(cliente.id(), veiculoId, List.of(servico.id()));
        gestao.iniciarDiagnostico(ordemId);
        gestao.enviarOrcamento(ordemId);

        gestao.reprovarOrcamento(ordemId);
        gestao.finalizarPeloAtendente(ordemId);
        verify(itens).reprovarOrcamento(ordemId);
        verify(itens).finalizarPeloAtendente(ordemId);
    }

    @Test
    void coordenaRodadaDeAdicionalAprovadaAntesDeRetomarExecucao() {
        Servico adicional = new Servico("Freios", new BigDecimal("80.00"));
        when(servicos.buscarPorId(adicional.id())).thenReturn(Optional.of(adicional));
        UUID ordemId = gestao.receber(cliente.id(), veiculoId, List.of(servico.id()));
        gestao.iniciarDiagnostico(ordemId);
        gestao.enviarOrcamento(ordemId);
        gestao.aprovarOrcamento(ordemId);
        gestao.iniciarExecucao(ordemId);
        gestao.iniciarDiagnosticoAdicional(ordemId);
        DadosServicoDaOS adicionado = gestao.adicionarServicoAdicional(ordemId, adicional.id());
        gestao.enviarOrcamento(ordemId);
        gestao.aprovarServicoAdicional(ordemId, adicionado.id());

        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, persistida.get().status());
        assertTrue(persistida.get().servicos().getLast().adicional());
    }
}
