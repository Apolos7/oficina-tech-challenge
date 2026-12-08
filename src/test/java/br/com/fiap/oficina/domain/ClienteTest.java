package br.com.fiap.oficina.domain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClienteTest {
    @Test
    void identificaClienteEValidaDados() {
        assertEquals("52998224725", new Cliente("Ana", "529.982.247-25").documento());
        assertEquals("11222333000181", new Cliente("Empresa", "11.222.333/0001-81").documento());
        assertThrows(IllegalArgumentException.class, () -> new Cliente("Ana", "11111111111"));
        assertThrows(IllegalArgumentException.class, () -> new Cliente(" ", "52998224725"));
        Cliente cliente = new Cliente("Ana", "52998224725");
        cliente.atualizarNome("Maria");
        assertThrows(IllegalArgumentException.class, () -> cliente.atualizarNome(null));
        assertEquals("Maria", cliente.nome());
    }

    @Test
    void incluiEAtualizaVeiculosPelaRaiz() {
        Cliente cliente = new Cliente("Ana", "52998224725");
        cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 2020);
        cliente.incluirVeiculo("XYZ1A23", "Ford", "Ka", 2021);
        assertEquals(2, cliente.veiculos().size());
        cliente.atualizarVeiculo("ABC1234", "Fiat", "Argo", 2022);
        assertEquals(new Veiculo("ABC1234", "Fiat", "Argo", 2022), cliente.veiculos().get(0));
        assertThrows(UnsupportedOperationException.class, () -> cliente.veiculos().clear());
        assertThrows(IllegalArgumentException.class, () -> cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 2020));
        assertThrows(IllegalArgumentException.class, () -> cliente.atualizarVeiculo("ZZZ1234", "Fiat", "Uno", 2020));
        assertEquals(2, cliente.veiculos().size());
    }

    @Test
    void rejeitaVeiculoInvalidoSemAlterarVinculo() {
        Cliente cliente = new Cliente("Ana", "52998224725");
        assertThrows(IllegalArgumentException.class, () -> cliente.incluirVeiculo("ABC-1234", "Fiat", "Uno", 2020));
        assertThrows(IllegalArgumentException.class, () -> cliente.incluirVeiculo("ABC1234", " ", "Uno", 2020));
        assertThrows(IllegalArgumentException.class, () -> cliente.incluirVeiculo("ABC1234", "Fiat", null, 2020));
        assertThrows(IllegalArgumentException.class, () -> cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 0));
        assertTrue(cliente.veiculos().isEmpty());
        cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 2020);
        assertThrows(IllegalArgumentException.class, () -> cliente.atualizarVeiculo("ABC1234", "Fiat", "", 2022));
        assertEquals("Uno", cliente.veiculos().get(0).modelo());
    }
}
