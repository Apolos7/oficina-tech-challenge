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
        ItemDoServico item = ordem.adicionarItem(servico.id(), itemEstoqueId, 2);

        assertEquals(servicoCatalogoId, servico.servicoId());
        assertEquals("Troca de óleo", servico.descricao());
        assertEquals(new BigDecimal("120.00"), servico.precoAplicado());
        assertEquals(itemEstoqueId, item.itemEstoqueId());
        assertEquals(2, item.quantidade());
        assertEquals(ItemDoServico.Status.PREVISTO, item.status());
        assertEquals(1, ordem.servicos().size());
        assertEquals(1, servico.itens().size());
    }

    @Test
    void permiteVariosItensPorServicoEProtegeColecoes() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1);
        ordem.adicionarItem(servico.id(), UUID.randomUUID(), 3);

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
        assertThrows(NullPointerException.class, () -> ordem.adicionarItem(servico.id(), null, 1));
        assertThrows(IllegalArgumentException.class, () -> ordem.adicionarItem(servico.id(), UUID.randomUUID(), 0));
        assertThrows(IllegalArgumentException.class, () -> ordem.adicionarItem(servico.id(), UUID.randomUUID(), -1));
        assertEquals(1, ordem.servicos().size());
        assertTrue(servico.itens().isEmpty());
    }

    @Test
    void excluiSomenteItemPrevistoEQuePertenceAoServicoDaOrdem() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ItemDoServico previsto = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1);
        ItemDoServico reservado = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1);

        ordem.excluirItemPrevisto(servico.id(), previsto.id());

        assertEquals(1, servico.itens().size());
        ordem.aprovarOrcamento();
        ordem.registrarItemReservado(servico.id(), reservado.id());
        assertThrows(IllegalStateException.class, () -> ordem.excluirItemPrevisto(servico.id(), reservado.id()));
        assertThrows(IllegalStateException.class, () -> ordem.excluirItemPrevisto(UUID.randomUUID(), previsto.id()));
    }

    @Test
    void percorreCicloDeReservaEUtilizacaoUmaUnicaVez() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ItemDoServico item = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1);

        assertThrows(IllegalStateException.class, () -> ordem.registrarItemUtilizado(servico.id(), item.id()));
        assertThrows(IllegalStateException.class, () -> ordem.registrarItemReservado(servico.id(), item.id()));
        ordem.aprovarOrcamento();
        ordem.registrarItemReservado(servico.id(), item.id());
        ordem.registrarItemUtilizado(servico.id(), item.id());

        assertEquals(ItemDoServico.Status.UTILIZADO, item.status());
        assertThrows(IllegalStateException.class, () -> ordem.registrarItemUtilizado(servico.id(), item.id()));
        assertThrows(IllegalStateException.class, () -> ordem.registrarItemReservado(servico.id(), item.id()));
    }

    @Test
    void reprovaOrcamentoFinalizaERegistraCancelamentoDosItensPrevistos() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ItemDoServico previsto = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1);

        ordem.reprovarOrcamento();

        assertEquals(OrdemDeServico.Status.FINALIZADA, ordem.status());
        assertEquals(ItemDoServico.Status.CANCELADO, previsto.status());
        assertThrows(IllegalStateException.class, () -> ordem.adicionarServico(UUID.randomUUID(), "Outro", BigDecimal.ONE));
        assertThrows(IllegalStateException.class, () -> ordem.registrarItemUtilizado(servico.id(), previsto.id()));
        assertThrows(IllegalStateException.class, ordem::reprovarOrcamento);
    }

    @Test
    void exclusaoDeEnganoSoAconteceAntesDaAprovacao() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ItemDoServico previsto = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1);

        ordem.aprovarOrcamento();

        assertThrows(IllegalStateException.class, () -> ordem.excluirItemPrevisto(servico.id(), previsto.id()));
        assertEquals(ItemDoServico.Status.PREVISTO, previsto.status());
    }

    private OrdemDeServico criarOrdem() {
        Cliente cliente = new Cliente("Ana", "52998224725");
        Veiculo veiculo = cliente.incluirVeiculo("ABC1234", "Marca", "Modelo", 2020);
        return OrdemDeServico.receber(cliente, veiculo.id());
    }
}
