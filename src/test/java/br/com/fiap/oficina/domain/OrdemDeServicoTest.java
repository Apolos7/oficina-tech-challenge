package br.com.fiap.oficina.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrdemDeServicoTest {
    @Test
    void recebeOrdemParaVeiculoDoCliente() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        Veiculo veiculo = cliente.incluirVeiculo("ABC1234", "Marca", "Modelo", 2020);

        OrdemDeServico ordem = OrdemDeServico.receber(cliente, veiculo.id());

        assertNotNull(ordem.id());
        assertEquals(cliente.id(), ordem.clienteId());
        assertEquals(veiculo.id(), ordem.veiculoId());
        assertEquals(OrdemDeServico.Status.RECEBIDA, ordem.status());
        assertNotEquals(ordem.id(), OrdemDeServico.receber(cliente, veiculo.id()).id());
    }

    @Test
    void rejeitaVeiculoDeOutroClienteOuAusente() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        Cliente outro = new Cliente("Bia", "52998224725", "bia@example.com", null);
        Veiculo veiculo = outro.incluirVeiculo("ABC1234", "Marca", "Modelo", 2020);

        assertThrows(IllegalArgumentException.class, () -> OrdemDeServico.receber(cliente, veiculo.id()));
        assertThrows(NullPointerException.class, () -> OrdemDeServico.receber(cliente, null));
        assertThrows(NullPointerException.class, () -> OrdemDeServico.receber(null, UUID.randomUUID()));
    }
}
