package br.com.fiap.oficina.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrdemDeServicoCiclosTest {
    @Test
    void exigeServicoParaDiagnosticoEOrcamentoEImpoeComposicaoCongelada() {
        OrdemDeServico ordem = criarOrdem();

        assertThrows(IllegalStateException.class, ordem::iniciarDiagnostico);
        assertEquals(OrdemDeServico.Status.RECEBIDA, ordem.status());
        ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ServicoDaOS solicitado = ordem.servicos().getFirst();
        ordem.adicionarServicoAdicional(UUID.randomUUID(), "Correia", BigDecimal.ONE);
        Orcamento orcamento = ordem.gerarOrcamento();

        assertEquals(new BigDecimal("11"), orcamento.valorTotal());
        assertEquals(1, ordem.rodadaOrcamento());
        assertThrows(IllegalStateException.class,
                () -> ordem.adicionarItem(solicitado.id(), UUID.randomUUID(), 1, BigDecimal.ONE));
        assertThrows(IllegalStateException.class,
                () -> ordem.adicionarServicoAdicional(UUID.randomUUID(), "Bomba", BigDecimal.ONE));
        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, ordem.status());
    }

    @Test
    void aprovacaoInicialAprovaTodosOsServicosMasMantemOsAguardandoAteInicioDoMecanico() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS solicitado = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ServicoDaOS adicionalInicial = ordem.adicionarServicoAdicional(UUID.randomUUID(), "Correia", BigDecimal.ONE);
        ordem.gerarOrcamento();

        ordem.aprovarOrcamento();

        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, ordem.status());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.APROVADO, solicitado.situacaoOrcamentaria());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.APROVADO, adicionalInicial.situacaoOrcamentaria());
        assertTrue(ordem.totalPendente().signum() == 0);
        assertThrows(IllegalStateException.class, ordem::aprovarOrcamento);
        ordem.iniciarExecucao();
        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, ordem.status());
    }

    @Test
    void distingueRejeicaoInicialDoEncerramentoAntecipadoDoAtendente() {
        OrdemDeServico rejeitada = criarOrdem();
        ServicoDaOS servicoRejeitado = rejeitada.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        rejeitada.adicionarItem(servicoRejeitado.id(), UUID.randomUUID(), 1, BigDecimal.ONE);
        rejeitada.iniciarDiagnostico();
        rejeitada.gerarOrcamento();
        rejeitada.reprovarOrcamento();

        assertEquals(OrdemDeServico.Status.FINALIZADA, rejeitada.status());
        assertEquals(OrdemDeServico.FormaEncerramento.REJEICAO_INICIAL, rejeitada.formaEncerramento());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.RECUSADO, servicoRejeitado.situacaoOrcamentaria());
        assertEquals(ItemDoServico.Status.CANCELADO, servicoRejeitado.itens().getFirst().status());

        OrdemDeServico atendente = criarOrdem();
        ServicoDaOS servicoEncerrado = atendente.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        atendente.iniciarDiagnostico();
        atendente.gerarOrcamento();
        atendente.finalizarPeloAtendenteAntesDaDecisao();

        assertEquals(OrdemDeServico.Status.FINALIZADA, atendente.status());
        assertEquals(OrdemDeServico.FormaEncerramento.ATENDENTE_ANTES_DA_DECISAO, atendente.formaEncerramento());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.RECUSADO, servicoEncerrado.situacaoOrcamentaria());
    }

    @Test
    void atendenteNaoPodeEncerrarDepoisDeQualquerDecisaoDoCliente() {
        OrdemDeServico ordem = criarOrdem();
        ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();

        assertThrows(IllegalStateException.class, ordem::finalizarPeloAtendenteAntesDaDecisao);
        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, ordem.status());
        assertEquals(OrdemDeServico.FormaEncerramento.REJEICAO_INICIAL, criarOrdemRejeitada().formaEncerramento());
    }

    @Test
    void decideAdicionaisIndividualmenteEmRodadasSucessivasEPreservaDecisoesAnteriores() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS inicial = ordem.adicionarServico(UUID.randomUUID(), "Revisão", new BigDecimal("100.00"));
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();
        ordem.iniciarExecucao();
        ordem.iniciarDiagnostico();
        ServicoDaOS aprovado = ordem.adicionarServicoAdicional(UUID.randomUUID(), "Correia", new BigDecimal("30.00"));
        ServicoDaOS recusado = ordem.adicionarServicoAdicional(UUID.randomUUID(), "Bomba", new BigDecimal("50.00"));
        ordem.gerarOrcamento();

        ordem.aprovarServicoAdicional(aprovado.id());

        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, ordem.status());
        assertEquals(new BigDecimal("130.00"), ordem.totalAprovado());
        assertEquals(new BigDecimal("50.00"), ordem.totalPendente());
        assertThrows(IllegalStateException.class, ordem::iniciarDiagnostico);
        ordem.recusarServicoAdicional(recusado.id());

        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, ordem.status());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.APROVADO, aprovado.situacaoOrcamentaria());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.RECUSADO, recusado.situacaoOrcamentaria());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.APROVADO, inicial.situacaoOrcamentaria());
        assertEquals(Orcamento.Status.DECIDIDO_POR_SERVICO, ordem.orcamento().status());

        ordem.iniciarDiagnostico();
        ServicoDaOS terceiraRodada = ordem.adicionarServicoAdicional(UUID.randomUUID(), "Alternador", new BigDecimal("70.00"));
        ordem.gerarOrcamento();
        assertEquals(3, ordem.rodadaOrcamento());
        ordem.recusarServicoAdicional(terceiraRodada.id());
        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, ordem.status());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.APROVADO, aprovado.situacaoOrcamentaria());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.RECUSADO, recusado.situacaoOrcamentaria());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.RECUSADO, terceiraRodada.situacaoOrcamentaria());
    }

    @Test
    void finalizacaoPeloMecanicoExigeConclusaoEEntregaConfereOsECliente() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS servico = ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();
        ordem.iniciarExecucao();

        assertThrows(IllegalStateException.class, ordem::finalizarPeloMecanico);
        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, ordem.status());
        ordem.iniciarExecucaoServico(servico.id());
        ordem.concluirExecucaoServico(servico.id());
        ordem.finalizarPeloMecanico();

        assertEquals(OrdemDeServico.Status.FINALIZADA, ordem.status());
        assertEquals(OrdemDeServico.FormaEncerramento.MECANICO, ordem.formaEncerramento());
        assertThrows(IllegalArgumentException.class, () -> ordem.registrarEntrega(UUID.randomUUID(), ordem.clienteId()));
        assertThrows(IllegalArgumentException.class, () -> ordem.registrarEntrega(ordem.id(), UUID.randomUUID()));
        assertEquals(OrdemDeServico.Status.FINALIZADA, ordem.status());
        ordem.registrarEntrega(ordem.id(), ordem.clienteId());
        assertEquals(OrdemDeServico.Status.ENTREGUE, ordem.status());
    }

    private OrdemDeServico criarOrdem() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        Veiculo veiculo = cliente.incluirVeiculo("ABC1234", "Marca", "Modelo", 2020);
        return OrdemDeServico.receber(cliente, veiculo.id());
    }

    private OrdemDeServico criarOrdemRejeitada() {
        OrdemDeServico ordem = criarOrdem();
        ordem.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.reprovarOrcamento();
        return ordem;
    }
}
