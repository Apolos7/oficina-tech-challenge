package br.com.fiap.oficina.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrdemDeServicoServicosTest {
    @Test
    void unificaServicosSolicitadosEAdicionaisPreservandoPrecoEReferencia() {
        OrdemDeServico ordem = criarOrdem();
        UUID catalogoId = UUID.randomUUID();
        ServicoDaOS solicitado = ordem.adicionarServico(catalogoId, "Revisão", new BigDecimal("100.00"));

        assertFalse(solicitado.adicional());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.PENDENTE, solicitado.situacaoOrcamentaria());
        assertThrows(IllegalStateException.class,
                () -> ordem.adicionarServicoAdicional(catalogoId, "Trocar correia", new BigDecimal("50.00")));

        ordem.iniciarDiagnostico();
        assertThrows(IllegalStateException.class,
                () -> ordem.adicionarServico(catalogoId, "Serviço solicitado fora da recepção", BigDecimal.ONE));
        ServicoDaOS adicional = ordem.adicionarServicoAdicional(catalogoId, "Trocar correia", new BigDecimal("50.00"));

        assertTrue(adicional.adicional());
        assertEquals(catalogoId, adicional.servicoId());
        assertEquals(new BigDecimal("50.00"), adicional.precoAplicado());
        assertEquals(2, ordem.servicos().size());
    }

    @Test
    void calculaTotaisPendenteEAprovadoPelosServicosAtivosEItens() {
        OrdemDeServico ordem = criarOrdem();
        ServicoDaOS solicitado = ordem.adicionarServico(UUID.randomUUID(), "Revisão", new BigDecimal("100.00"));
        ordem.adicionarItem(solicitado.id(), UUID.randomUUID(), 2, new BigDecimal("10.00"));
        ordem.iniciarDiagnostico();
        assertEquals(new BigDecimal("120.00"), ordem.totalPendente());
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();
        assertEquals(new BigDecimal("120.00"), ordem.totalAprovado());
        assertEquals(BigDecimal.ZERO, ordem.totalPendente());

        ordem.iniciarExecucao();
        ordem.iniciarDiagnostico();
        ServicoDaOS adicional = ordem.adicionarServicoAdicional(UUID.randomUUID(), "Correia", new BigDecimal("50.00"));
        ordem.adicionarItem(adicional.id(), UUID.randomUUID(), 1, new BigDecimal("5.00"));
        assertEquals(new BigDecimal("55.00"), ordem.totalPendente());
        ordem.gerarOrcamento();
        ordem.recusarServicoAdicional(adicional.id());

        assertEquals(new BigDecimal("120.00"), ordem.totalAprovado());
        assertEquals(BigDecimal.ZERO, ordem.totalPendente());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.RECUSADO, adicional.situacaoOrcamentaria());
    }

    @Test
    void impedeExecucaoDeServicoPendenteOuRecusado() {
        OrdemDeServico pendente = criarOrdem();
        ServicoDaOS servicoPendente = pendente.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        pendente.iniciarDiagnostico();
        pendente.gerarOrcamento();
        assertThrows(IllegalStateException.class, () -> pendente.iniciarExecucaoServico(servicoPendente.id()));

        OrdemDeServico recusada = criarOrdem();
        ServicoDaOS servicoRecusado = recusada.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        recusada.iniciarDiagnostico();
        recusada.gerarOrcamento();
        recusada.reprovarOrcamento();
        assertThrows(IllegalStateException.class, () -> recusada.iniciarExecucaoServico(servicoRecusado.id()));

        OrdemDeServico aprovada = criarOrdem();
        ServicoDaOS servicoAprovado = aprovada.adicionarServico(UUID.randomUUID(), "Revisão", BigDecimal.TEN);
        aprovada.iniciarDiagnostico();
        aprovada.gerarOrcamento();
        aprovada.aprovarOrcamento();
        aprovada.iniciarExecucao();
        aprovada.iniciarExecucaoServico(servicoAprovado.id());
        aprovada.concluirExecucaoServico(servicoAprovado.id());

        assertEquals(ServicoDaOS.SituacaoExecucao.CONCLUIDO, servicoAprovado.situacaoExecucao());
        assertThrows(IllegalStateException.class, () -> aprovada.iniciarExecucaoServico(servicoAprovado.id()));
        assertThrows(IllegalStateException.class, () -> aprovada.concluirExecucaoServico(servicoAprovado.id()));
    }

    private OrdemDeServico criarOrdem() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        Veiculo veiculo = cliente.incluirVeiculo("ABC1234", "Marca", "Modelo", 2020);
        return OrdemDeServico.receber(cliente, veiculo.id());
    }
}
