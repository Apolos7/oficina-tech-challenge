package br.com.fiap.oficina.domain;

import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrdemDeServicoItensTest {
    @Test
    void registraServicosSolicitadosNaRecepcaoEItensDuranteDiagnostico() {
        OrdemDeServico ordem = criarOrdem();
        UUID servicoCatalogoId = UUID.randomUUID();
        UUID itemEstoqueId = UUID.randomUUID();
        ServicoDaOS servico = ordem.adicionarServico(servicoCatalogoId, "Troca de óleo", new BigDecimal("120.00"));

        assertThrows(IllegalStateException.class, () -> ordem.adicionarServicoAdicional(UUID.randomUUID(), "Reparo", BigDecimal.ONE));
        ordem.iniciarDiagnostico();
        ItemDoServico item = ordem.adicionarItem(servico.id(), itemEstoqueId, 2, new BigDecimal("4.50"));

        assertEquals(servicoCatalogoId, servico.servicoId());
        assertEquals("Troca de óleo", servico.descricao());
        assertEquals(new BigDecimal("120.00"), servico.precoAplicado());
        assertFalse(servico.adicional());
        assertEquals(itemEstoqueId, item.itemEstoqueId());
        assertEquals(2, item.quantidade());
        assertEquals(new BigDecimal("4.50"), item.precoUnitarioAplicado());
        assertEquals(new BigDecimal("9.00"), item.valorTotal());
        assertEquals(ItemDoServico.Status.PENDENTE, item.status());
    }

    @Test
    void protegeColecoesERejeitaInclusoesInvalidasSemAlterarAgregado() {
        OrdemDeServico ordem = criarOrdem();
        assertThrows(IllegalArgumentException.class, () -> ordem.adicionarServico(UUID.randomUUID(), " ", BigDecimal.TEN));
        assertThrows(NullPointerException.class, () -> ordem.adicionarServico(UUID.randomUUID(), "Revisão", null));
        assertThrows(IllegalArgumentException.class, () -> ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.valueOf(-1)));
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        assertThrows(NullPointerException.class, () -> ordem.adicionarItem(servico.id(), null, 1, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> ordem.adicionarItem(servico.id(), UUID.randomUUID(), 0, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> ordem.adicionarItem(servico.id(), UUID.randomUUID(), -1, BigDecimal.ONE));
        assertEquals(1, ordem.servicos().size());
        assertTrue(servico.itens().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> ordem.servicos().clear());
    }

    @Test
    void cancelaItemPendenteDuranteDiagnosticoEAntesDoEnvioMantendoRastreio() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ItemDoServico previsto = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);
        ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);

        ordem.cancelarItem(servico.id(), previsto.id());

        assertEquals(2, servico.itens().size());
        assertEquals(ItemDoServico.Status.CANCELADO, previsto.status());
        ordem.gerarOrcamento();
        assertThrows(IllegalStateException.class, () -> ordem.cancelarItem(servico.id(), servico.itens().get(1).id()));
        assertThrows(IllegalStateException.class, () -> ordem.cancelarItem(UUID.randomUUID(), previsto.id()));
    }

    @Test
    void reservaNaInclusaoDuranteDiagnosticoEPermiteCancelarComRastreio() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ItemDoServico item = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 2, BigDecimal.ONE);

        assertEquals(ItemDoServico.Status.PENDENTE, item.status());
        ordem.registrarItemReservado(servico.id(), item.id());
        assertEquals(ItemDoServico.Status.RESERVADO, item.status());
        ordem.cancelarItem(servico.id(), item.id());

        assertEquals(ItemDoServico.Status.CANCELADO, item.status());
        assertEquals(1, servico.itens().size());
    }

    @Test
    void bloqueiaExecucaoDaOSEnquantoHaServicoPendente() {
        OrdemDeServico ordem = criarOrdem();
        ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();

        assertThrows(IllegalStateException.class, ordem::iniciarExecucao);
        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, ordem.status());
    }

    @Test
    void bloqueiaSomenteServicoComItemPendenteEPermiteIniciarAposReserva() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS comItemPendente = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ServicoDaOS semItemPendente = ordem.adicionarServico(UUID.randomUUID(), "Alinhamento", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ItemDoServico item = ordem.adicionarItem(comItemPendente.id(), UUID.randomUUID(), 1, BigDecimal.ONE);
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();

        ordem.iniciarExecucao();
        ordem.iniciarExecucaoServico(semItemPendente.id(), Instant.now());
        assertThrows(IllegalStateException.class, () -> ordem.iniciarExecucaoServico(comItemPendente.id(), Instant.now()));

        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, ordem.status());
        assertEquals(ServicoDaOS.SituacaoExecucao.EM_EXECUCAO, semItemPendente.situacaoExecucao());
        assertEquals(ServicoDaOS.SituacaoExecucao.NAO_INICIADO, comItemPendente.situacaoExecucao());
        assertEquals(ItemDoServico.Status.PENDENTE, item.status());

        ordem.registrarItemReservado(comItemPendente.id(), item.id());
        ordem.iniciarExecucaoServico(comItemPendente.id(), Instant.now());

        assertEquals(ServicoDaOS.SituacaoExecucao.EM_EXECUCAO, comItemPendente.situacaoExecucao());
        assertEquals(ItemDoServico.Status.RESERVADO, item.status());
    }

    @Test
    void percorreCicloDoItemReservadoEUtilizadoUmaUnicaVezDuranteExecucaoDoServico() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ItemDoServico item = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);
        ordem.gerarOrcamento();

        assertThrows(IllegalStateException.class, () -> ordem.registrarItemUtilizado(servico.id(), item.id()));
        assertThrows(IllegalStateException.class, () -> ordem.registrarItemReservado(servico.id(), item.id()));
        ordem.aprovarOrcamento();
        ordem.iniciarExecucao();
        assertThrows(IllegalStateException.class, () -> ordem.iniciarExecucaoServico(servico.id(), Instant.now()));
        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, ordem.status());
        assertEquals(ServicoDaOS.SituacaoExecucao.NAO_INICIADO, servico.situacaoExecucao());
        assertEquals(ItemDoServico.Status.PENDENTE, item.status());
        ordem.registrarItemReservado(servico.id(), item.id());
        ordem.iniciarExecucaoServico(servico.id(), Instant.now());
        ordem.registrarItemUtilizado(servico.id(), item.id());
        ordem.concluirServico(servico.id(), Instant.now());

        assertEquals(ItemDoServico.Status.UTILIZADO, item.status());
        assertEquals(ServicoDaOS.SituacaoExecucao.CONCLUIDO, servico.situacaoExecucao());
        assertThrows(IllegalStateException.class, () -> ordem.registrarItemUtilizado(servico.id(), item.id()));
    }

    @Test
    void rejeicaoInicialFinalizaRegistraFormaDeEncerramentoECancelaItens() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ItemDoServico item = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);
        ordem.gerarOrcamento();

        ordem.reprovarOrcamento();

        assertEquals(OrdemDeServico.Status.FINALIZADA, ordem.status());
        assertEquals(OrdemDeServico.FormaEncerramento.REPROVACAO_ORCAMENTO_INICIAL, ordem.formaEncerramento());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.RECUSADO, servico.situacaoOrcamentaria());
        assertEquals(ItemDoServico.Status.CANCELADO, item.status());
        assertThrows(IllegalStateException.class, ordem::reprovarOrcamento);
    }

    @Test
    void requerServicoParaDiagnosticoEOrcamento() {
        OrdemDeServico ordem = criarOrdem();

        assertThrows(IllegalStateException.class, ordem::iniciarDiagnostico);
        assertEquals(OrdemDeServico.Status.RECEBIDA, ordem.status());
    }

    private OrdemDeServico criarOrdem() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        Veiculo veiculo = cliente.incluirVeiculo("ABC1234", "Marca", "Modelo", 2020);
        return OrdemDeServico.receber(cliente, veiculo.id());
    }
}
