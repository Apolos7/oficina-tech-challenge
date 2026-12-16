package br.com.fiap.oficina.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrdemDeServicoItensTest {
    @Test
    void adicionaServicoEItensRastreaveisPelaRaiz() {
        OrdemDeServico ordem = criarOrdem();
        UUID servicoCatalogoId = UUID.randomUUID();
        UUID itemEstoqueId = UUID.randomUUID();

        ServicoDaOS servico = ordem.adicionarServico(servicoCatalogoId, "Troca de óleo", new BigDecimal("120.00"));
        ItemDoServico item = ordem.adicionarItem(servico.id(), itemEstoqueId, 2, new BigDecimal("4.50"));

        assertEquals(servicoCatalogoId, servico.servicoId());
        assertEquals("Troca de óleo", servico.descricao());
        assertEquals(new BigDecimal("120.00"), servico.precoAplicado());
        assertEquals(itemEstoqueId, item.itemEstoqueId());
        assertEquals(2, item.quantidade());
        assertEquals(new BigDecimal("4.50"), item.precoUnitarioAplicado());
        assertEquals(new BigDecimal("9.00"), item.valorTotal());
        assertFalse(servico.adicional());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.PENDENTE, servico.situacaoOrcamentaria());
        assertEquals(ItemDoServico.Status.PREVISTO, item.status());
        assertEquals(1, ordem.servicos().size());
        assertEquals(1, servico.itens().size());
    }

    @Test
    void permiteVariosItensPorServicoEProtegeColecoes() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);
        ordem.adicionarItem(servico.id(), UUID.randomUUID(), 3, BigDecimal.ONE);

        assertEquals(2, servico.itens().size());
        assertThrows(UnsupportedOperationException.class, () -> servico.itens().clear());
        assertThrows(UnsupportedOperationException.class, () -> ordem.servicos().clear());
    }

    @Test
    void rejeitaInclusoesInvalidasSemAlterarAgregado() {
        OrdemDeServico ordem = criarOrdem();
        assertThrows(NullPointerException.class, () -> ordem.adicionarServico(null, "Revisão", BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> ordem.adicionarServico(UUID.randomUUID(), " ", BigDecimal.TEN));
        assertThrows(NullPointerException.class, () -> ordem.adicionarServico(UUID.randomUUID(), "Revisão", null));
        assertThrows(IllegalArgumentException.class, () -> ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.valueOf(-1)));
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        assertThrows(NullPointerException.class, () -> ordem.adicionarItem(servico.id(), null, 1, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> ordem.adicionarItem(servico.id(), UUID.randomUUID(), 0, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> ordem.adicionarItem(servico.id(), UUID.randomUUID(), -1, BigDecimal.ONE));
        assertEquals(1, ordem.servicos().size());
        assertTrue(servico.itens().isEmpty());
    }

    @Test
    void excluiSomenteItemPrevistoEQuePertenceAoServicoDaOrdem() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ItemDoServico previsto = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);
        ItemDoServico reservado = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);

        ordem.excluirItemPrevisto(servico.id(), previsto.id());

        assertEquals(1, servico.itens().size());
        aprovarOrcamento(ordem);
        ordem.registrarItemReservado(servico.id(), reservado.id());
        assertThrows(IllegalStateException.class, () -> ordem.excluirItemPrevisto(servico.id(), reservado.id()));
        assertThrows(IllegalStateException.class, () -> ordem.excluirItemPrevisto(UUID.randomUUID(), previsto.id()));
    }

    @Test
    void percorreCicloDeReservaEUtilizacaoUmaUnicaVez() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ItemDoServico item = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);

        assertThrows(IllegalStateException.class, () -> ordem.registrarItemUtilizado(servico.id(), item.id()));
        assertThrows(IllegalStateException.class, () -> ordem.registrarItemReservado(servico.id(), item.id()));
        aprovarOrcamento(ordem);
        ordem.registrarItemReservado(servico.id(), item.id());
        ordem.iniciarExecucao();
        ordem.registrarItemUtilizado(servico.id(), item.id());

        assertEquals(ItemDoServico.Status.UTILIZADO, item.status());
        assertThrows(IllegalStateException.class, () -> ordem.registrarItemUtilizado(servico.id(), item.id()));
        assertThrows(IllegalStateException.class, () -> ordem.registrarItemReservado(servico.id(), item.id()));
    }

    @Test
    void reprovaOrcamentoFinalizaERegistraCancelamentoDosItensPrevistos() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ItemDoServico previsto = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);

        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.reprovarOrcamento();

        assertEquals(OrdemDeServico.Status.FINALIZADA, ordem.status());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.RECUSADO, servico.situacaoOrcamentaria());
        assertEquals(BigDecimal.ZERO, ordem.orcamento().valorPendente());
        assertEquals(ItemDoServico.Status.CANCELADO, previsto.status());
        assertThrows(IllegalStateException.class, () -> ordem.adicionarServico(UUID.randomUUID(), "Outro", BigDecimal.ONE));
        assertThrows(IllegalStateException.class, () -> ordem.registrarItemUtilizado(servico.id(), previsto.id()));
        assertThrows(IllegalStateException.class, ordem::reprovarOrcamento);
    }

    @Test
    void exclusaoDeEnganoSoAconteceAntesDaAprovacao() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ItemDoServico previsto = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);

        aprovarOrcamento(ordem);

        assertThrows(IllegalStateException.class, () -> ordem.excluirItemPrevisto(servico.id(), previsto.id()));
        assertEquals(ItemDoServico.Status.PREVISTO, previsto.status());
    }

    @Test
    void geraOrcamentoComValoresAplicadosEColocaOrdemAguardandoAprovacao() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", new BigDecimal("100.00"));
        ordem.adicionarItem(servico.id(), UUID.randomUUID(), 2, new BigDecimal("15.50"));

        assertThrows(IllegalStateException.class, ordem::gerarOrcamento);
        ordem.iniciarDiagnostico();
        Orcamento orcamento = ordem.gerarOrcamento();

        assertEquals(BigDecimal.ZERO, orcamento.valorAprovado());
        assertEquals(new BigDecimal("131.00"), orcamento.valorPendente());
        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, ordem.status());
        assertEquals(orcamento, ordem.orcamento());
        assertThrows(IllegalStateException.class, ordem::gerarOrcamento);
        assertThrows(IllegalStateException.class, () -> ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE));
    }

    @Test
    void aprovacaoLiberaInicioDaExecucaoERejeicaoSoOcorreAguardandoDecisao() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);

        assertThrows(IllegalStateException.class, ordem::aprovarOrcamento);
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.APROVADO, servico.situacaoOrcamentaria());
        assertEquals(new BigDecimal("11"), ordem.orcamento().valorAprovado());
        assertEquals(BigDecimal.ZERO, ordem.orcamento().valorPendente());
        ordem.iniciarExecucao();
        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, ordem.status());
        assertThrows(IllegalStateException.class, ordem::reprovarOrcamento);
    }

    private OrdemDeServico criarOrdem() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        Veiculo veiculo = cliente.incluirVeiculo("ABC1234", "Marca", "Modelo", 2020);
        return OrdemDeServico.receber(cliente, veiculo.id());
    }

    private void aprovarOrcamento(OrdemDeServico ordem) {
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();
    }
}
