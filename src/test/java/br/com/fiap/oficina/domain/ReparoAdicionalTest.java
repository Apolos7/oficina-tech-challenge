package br.com.fiap.oficina.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReparoAdicionalTest {
    @Test
    void criaPropostaReferenciandoServicoDoCatalogoSemExigirServicoNaOrdem() {
        OrdemDeServico ordem = criarOrdem();
        UUID servicoId = UUID.randomUUID();

        ReparoAdicional reparo = ordem.proporReparoAdicional(servicoId, "Trocar correia", new BigDecimal("250.00"));

        assertNotNull(reparo.id());
        assertEquals(servicoId, reparo.servicoId());
        assertEquals("Trocar correia", reparo.descricao());
        assertEquals(new BigDecimal("250.00"), reparo.valorProposto());
        assertEquals(ReparoAdicional.Status.PENDENTE, reparo.status());
        assertFalse(reparo.podeSerExecutado());
        assertFalse(reparo.elegivelParaCobranca());
        assertEquals(1, ordem.reparosAdicionais().size());
        assertThrows(UnsupportedOperationException.class, () -> ordem.reparosAdicionais().clear());
    }

    @Test
    void exigeReferenciaAoCatalogoEDadosValidos() {
        OrdemDeServico ordem = criarOrdem();
        UUID servicoId = UUID.randomUUID();

        assertThrows(NullPointerException.class, () -> ordem.proporReparoAdicional(null, "Trocar correia", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> ordem.proporReparoAdicional(servicoId, " ", BigDecimal.ONE));
        assertThrows(NullPointerException.class, () -> ordem.proporReparoAdicional(servicoId, "Trocar correia", null));
        assertThrows(IllegalArgumentException.class, () -> ordem.proporReparoAdicional(servicoId, "Trocar correia", BigDecimal.valueOf(-1)));
        assertTrue(ordem.reparosAdicionais().isEmpty());
    }

    @Test
    void impedeExecucaoECobrancaAntesDeAutorizacaoOuAposRecusa() {
        OrdemDeServico ordem = criarOrdem();
        UUID servicoId = UUID.randomUUID();
        ReparoAdicional pendente = ordem.proporReparoAdicional(servicoId, "Trocar correia", BigDecimal.ONE);
        ReparoAdicional recusado = ordem.proporReparoAdicional(servicoId, "Trocar bomba", BigDecimal.TEN);

        assertThrows(IllegalStateException.class, () -> ordem.registrarExecucaoReparoAdicional(pendente.id()));
        ordem.recusarReparoAdicional(recusado.id());
        assertThrows(IllegalStateException.class, () -> ordem.registrarExecucaoReparoAdicional(recusado.id()));
        assertFalse(recusado.elegivelParaCobranca());
        assertEquals(ReparoAdicional.Status.PENDENTE, pendente.status());
    }

    @Test
    void autorizacaoPermiteExecucaoEDefineElegibilidadeParaCobranca() {
        OrdemDeServico ordem = criarOrdem();
        ReparoAdicional reparo = ordem.proporReparoAdicional(UUID.randomUUID(), "Trocar correia", new BigDecimal("250.00"));

        ordem.autorizarReparoAdicional(reparo.id());

        assertTrue(reparo.podeSerExecutado());
        assertTrue(reparo.elegivelParaCobranca());
        ordem.registrarExecucaoReparoAdicional(reparo.id());
        assertEquals(ReparoAdicional.Status.EXECUTADO, reparo.status());
        assertFalse(reparo.podeSerExecutado());
        assertTrue(reparo.elegivelParaCobranca());
        assertThrows(IllegalStateException.class, () -> ordem.registrarExecucaoReparoAdicional(reparo.id()));
        assertThrows(IllegalStateException.class, () -> ordem.recusarReparoAdicional(reparo.id()));
    }

    @Test
    void ordensFinalizadasNaoAceitamMudancasNosReparos() {
        OrdemDeServico ordem = criarOrdem();
        ReparoAdicional reparo = ordem.proporReparoAdicional(UUID.randomUUID(), "Trocar correia", BigDecimal.ONE);
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.reprovarOrcamento();

        assertThrows(IllegalStateException.class, () -> ordem.autorizarReparoAdicional(reparo.id()));
        assertEquals(ReparoAdicional.Status.PENDENTE, reparo.status());
    }

    private OrdemDeServico criarOrdem() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        Veiculo veiculo = cliente.incluirVeiculo("ABC1234", "Marca", "Modelo", 2020);
        return OrdemDeServico.receber(cliente, veiculo.id());
    }
}
