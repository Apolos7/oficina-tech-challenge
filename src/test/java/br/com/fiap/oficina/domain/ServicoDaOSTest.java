package br.com.fiap.oficina.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ServicoDaOSTest {
    @Test
    void distingueServicoSolicitadoDeServicoAdicionalNaOrdem() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS solicitado = ordem.adicionarServico(UUID.randomUUID(), "Troca de óleo", new BigDecimal("100.00"));
        ordem.iniciarDiagnostico();
        ServicoDaOS adicional = ordem.adicionarServicoAdicional(UUID.randomUUID(), "Troca de correia", new BigDecimal("250.00"));

        assertFalse(solicitado.adicional());
        assertTrue(adicional.adicional());
        assertEquals(2, ordem.servicos().size());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.PENDENTE, adicional.situacaoOrcamentaria());
    }

    @Test
    void calculaTotaisAprovadoEPendentePelosServicosAtivosEItens() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS aprovado = ordem.adicionarServico(UUID.randomUUID(), "Revisão", new BigDecimal("100.00"));
        ServicoDaOS pendente = ordem.adicionarServico(UUID.randomUUID(), "Alinhamento", new BigDecimal("80.00"));
        ordem.iniciarDiagnostico();
        ordem.adicionarItem(aprovado.id(), UUID.randomUUID(), 2, new BigDecimal("5.00"));
        ItemDoServico cancelado = ordem.adicionarItem(aprovado.id(), UUID.randomUUID(), 1, new BigDecimal("7.00"));
        cancelado.cancelar();
        aprovado.aprovarOrcamento();

        Orcamento orcamento = ordem.orcamento();

        assertEquals(new BigDecimal("110.00"), orcamento.valorAprovado());
        assertEquals(new BigDecimal("80.00"), orcamento.valorPendente());
        pendente.recusarOrcamento();
        assertEquals(BigDecimal.ZERO, ordem.orcamento().valorPendente());
    }

    @Test
    void impedeExecucaoDeServicoPendenteOuRecusado() {
        OrdemDeServico comPendente = criarOrdem();
        ServicoDaOS pendente = comPendente.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        comPendente.iniciarDiagnostico();
        comPendente.gerarOrcamento();
        assertThrows(IllegalStateException.class, comPendente::iniciarExecucao);
        assertThrows(IllegalStateException.class, () -> comPendente.iniciarExecucaoServico(pendente.id()));

        OrdemDeServico comRecusado = criarOrdem();
        ServicoDaOS aprovado = comRecusado.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        ServicoDaOS recusado = comRecusado.adicionarServico(UUID.randomUUID(), "Alinhamento", BigDecimal.TEN);
        comRecusado.iniciarDiagnostico();
        comRecusado.gerarOrcamento();
        recusado.recusarOrcamento();
        comRecusado.aprovarOrcamento();
        comRecusado.iniciarExecucao();
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.APROVADO, aprovado.situacaoOrcamentaria());
        assertThrows(IllegalStateException.class, () -> comRecusado.iniciarExecucaoServico(recusado.id()));
        assertThrows(IllegalStateException.class, () -> comRecusado.concluirServico(recusado.id()));
    }

    @Test
    void servicoAprovadoPercorreSeuCicloDeExecucaoUmaVez() {
        ServicoDaOS servico = new ServicoDaOS(UUID.randomUUID(), "Revisão", BigDecimal.TEN, false);
        servico.aprovarOrcamento();
        servico.iniciarExecucao();
        servico.concluirExecucao();

        assertEquals(ServicoDaOS.SituacaoExecucao.CONCLUIDO, servico.situacaoExecucao());
        assertThrows(IllegalStateException.class, servico::iniciarExecucao);
        assertThrows(IllegalStateException.class, servico::concluirExecucao);
    }

    private OrdemDeServico criarOrdem() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        Veiculo veiculo = cliente.incluirVeiculo("ABC1234", "Marca", "Modelo", 2020);
        return OrdemDeServico.receber(cliente, veiculo.id());
    }
}
