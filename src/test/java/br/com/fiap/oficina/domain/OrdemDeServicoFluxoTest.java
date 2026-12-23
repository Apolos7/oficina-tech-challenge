package br.com.fiap.oficina.domain;

import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrdemDeServicoFluxoTest {
    @Test
    void atendentePodeFinalizarAntesDaPrimeiraDecisaoECancelaItens() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ItemDoServico item = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);
        ordem.gerarOrcamento();

        ordem.finalizarPeloAtendente();

        assertEquals(OrdemDeServico.Status.FINALIZADA, ordem.status());
        assertEquals(OrdemDeServico.FormaEncerramento.ENCERRAMENTO_ATENDENTE, ordem.formaEncerramento());
        assertEquals(ItemDoServico.Status.CANCELADO, item.status());
        assertThrows(IllegalStateException.class, ordem::finalizarPeloAtendente);
    }

    @Test
    void atendenteNaoPodeFinalizarDepoisDaAprovacaoInicial() {
        OrdemDeServico ordem = criarOrdem();
        ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();

        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, ordem.status());
        assertThrows(IllegalStateException.class, ordem::finalizarPeloAtendente);
        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, ordem.status());
    }

    @Test
    void decideAdicionaisIndividualmenteERetornaAExecucaoAposTodasAsDecisoes() {
        OrdemDeServico ordem = criarOrdem();
        ordem.adicionarServico(UUID.randomUUID(), "Revisão", new BigDecimal("100.00"));
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();
        ordem.iniciarExecucao();
        ordem.iniciarDiagnosticoAdicional();
        ServicoDaOS aprovado = ordem.adicionarServicoAdicional(UUID.randomUUID(), "Troca de correia", new BigDecimal("50.00"));
        ServicoDaOS recusado = ordem.adicionarServicoAdicional(UUID.randomUUID(), "Troca de bomba", new BigDecimal("75.00"));
        ItemDoServico itemRecusado = ordem.adicionarItem(recusado.id(), UUID.randomUUID(), 1, BigDecimal.ONE);
        ordem.registrarItemReservado(recusado.id(), itemRecusado.id());
        ordem.gerarOrcamento();

        ordem.aprovarServicoAdicional(aprovado.id());

        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, ordem.status());
        assertEquals(new BigDecimal("150.00"), ordem.orcamento().valorAprovado());
        assertEquals(new BigDecimal("76.00"), ordem.orcamento().valorPendente());

        ordem.recusarServicoAdicional(recusado.id());

        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, ordem.status());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.RECUSADO, recusado.situacaoOrcamentaria());
        assertEquals(ItemDoServico.Status.CANCELADO, itemRecusado.status());
        assertEquals(BigDecimal.ZERO, ordem.orcamento().valorPendente());
        assertThrows(IllegalStateException.class, () -> ordem.aprovarServicoAdicional(recusado.id()));
    }

    @Test
    void bloqueiaInicioDeServicoComItemPendenteEPermiteExecucaoAposReserva() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ItemDoServico item = ordem.adicionarItem(servico.id(), UUID.randomUUID(), 1, BigDecimal.ONE);
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();
        ordem.iniciarExecucao();
        assertThrows(IllegalStateException.class, () -> ordem.iniciarExecucaoServico(servico.id(), Instant.now()));
        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, ordem.status());
        assertEquals(ServicoDaOS.SituacaoExecucao.NAO_INICIADO, servico.situacaoExecucao());
        assertEquals(ItemDoServico.Status.PENDENTE, item.status());

        ordem.registrarItemReservado(servico.id(), item.id());
        ordem.iniciarExecucaoServico(servico.id(), Instant.now());
        ordem.concluirServico(servico.id(), Instant.now());
        assertEquals(ServicoDaOS.SituacaoExecucao.CONCLUIDO, servico.situacaoExecucao());
    }

    @Test
    void finalizacaoMecanicaExigeServicosConcluidosEEntregaIdentificada() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();
        ordem.iniciarExecucao();

        assertThrows(IllegalStateException.class, ordem::finalizarExecucao);
        ordem.iniciarExecucaoServico(servico.id(), Instant.now());
        ordem.concluirServico(servico.id(), Instant.now());
        assertThrows(IllegalStateException.class, () -> ordem.registrarEntrega(ordem.id(), ordem.clienteId()));
        ordem.finalizarExecucao();

        assertEquals(OrdemDeServico.FormaEncerramento.CONCLUSAO_SERVICOS, ordem.formaEncerramento());
        assertThrows(IllegalArgumentException.class, () -> ordem.registrarEntrega(UUID.randomUUID(), ordem.clienteId()));
        assertThrows(IllegalArgumentException.class, () -> ordem.registrarEntrega(ordem.id(), UUID.randomUUID()));
        ordem.registrarEntrega(ordem.id(), ordem.clienteId());
        assertEquals(OrdemDeServico.Status.ENTREGUE, ordem.status());
    }

    private OrdemDeServico criarOrdem() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        Veiculo veiculo = cliente.incluirVeiculo("ABC1234", "Marca", "Modelo", 2020);
        return OrdemDeServico.receber(cliente, veiculo.id());
    }
}
