package br.com.fiap.oficina.domain;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class ClienteTest {

    @Test
    void contatoInvalidoNaoAlteraContatoExistente() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", "71999999999");
        assertThrows(IllegalArgumentException.class,
                () -> cliente.atualizarContato("nova@example.com", "123"));
        assertEquals("ana@example.com", cliente.email());
        assertEquals("71999999999", cliente.telefone());
    }

    @Test
    void exigeContatoValidoNaCriacao() {
        assertThrows(IllegalArgumentException.class, () -> new Cliente("Ana", "52998224725", null, null));
        assertThrows(IllegalArgumentException.class, () -> new Cliente("Ana", "52998224725", "invalido", null));
        assertThrows(IllegalArgumentException.class, () -> new Cliente("Ana", "52998224725", "ana@example.com", "123"));
        assertEquals("ana@example.com", new Cliente("Ana", "52998224725", "ana@example.com", null).email());
    }

    @Test
    void telefoneOpcionalExigeOnzeDigitosQuandoInformado() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", "71999999999");
        for (String invalido : new String[]{"7199999999", "719999999999", "(71)999999999", ""}) {
            assertThrows(IllegalArgumentException.class,
                    () -> cliente.atualizarContato("nova@example.com", invalido), invalido);
            assertEquals("ana@example.com", cliente.email());
            assertEquals("71999999999", cliente.telefone());
        }
        cliente.atualizarContato("ana@example.com", null);
        assertNull(cliente.telefone());
        cliente.atualizarContato("ana@example.com", "71999999999");
        assertEquals("71999999999", cliente.telefone());
        assertThrows(IllegalArgumentException.class,
                () -> new Cliente("Ana", "52998224725", "ana@example.com", "7199999999"));
    }

    @Test
    void validaFormatoDoEmailSemAlterarContatoEmCasoDeErro() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", "71999999999");
        for (String invalido : new String[]{"ana@empresa..com", "ana@.empresa.com", "ana@empresa.com.",
                "ana@-empresa.com", "ana@empresa-.com", "ana..silva@example.com", ".ana@example.com",
                "ana.@example.com", "ana@@example.com", "ana silva@example.com"}) {
            assertThrows(IllegalArgumentException.class, () -> cliente.atualizarContato(invalido, null), invalido);
            assertEquals("ana@example.com", cliente.email());
            assertEquals("71999999999", cliente.telefone());
        }
        for (String valido : new String[]{"ana.silva+oficina@example.com", "ANA@sub.empresa.com.br", "a@b.co"}) {
            cliente.atualizarContato(valido, null);
            assertEquals(valido, cliente.email());
        }
    }

    @Test
    void identificaClienteEValidaDados() {
        assertEquals("52998224725", new Cliente("Ana", "529.982.247-25", "contato@example.com", null).documento());
        assertEquals("11222333000181", new Cliente("Empresa", "11.222.333/0001-81", "contato@example.com", null).documento());
        assertThrows(IllegalArgumentException.class, () -> new Cliente("Ana", "11111111111", "contato@example.com", null));
        assertThrows(IllegalArgumentException.class, () -> new Cliente(" ", "52998224725", "contato@example.com", null));
        Cliente cliente = new Cliente("Ana", "52998224725", "contato@example.com", null);
        assertNotNull(cliente.id());
        assertNotEquals(cliente.id(), new Cliente("Ana", "52998224725", "contato@example.com", null).id());
        cliente.atualizarNome("Maria");
        assertThrows(IllegalArgumentException.class, () -> cliente.atualizarNome(null));
        assertEquals("Maria", cliente.nome());
    }

    @Test
    void incluiEAtualizaVeiculosPelaRaiz() {
        Cliente cliente = new Cliente("Ana", "52998224725", "contato@example.com", null);
        Veiculo primeiro = cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 2020);
        Veiculo segundo = cliente.incluirVeiculo("XYZ1A23", "Ford", "Ka", 2021);
        assertNotNull(primeiro.id());
        assertNotEquals(primeiro.id(), segundo.id());
        assertTrue(cliente.possuiVeiculo(primeiro.id()));
        assertFalse(cliente.possuiVeiculo(UUID.randomUUID()));
        assertEquals(2, cliente.veiculos().size());
        cliente.atualizarVeiculo(primeiro.id(), "DEF5678", "Fiat", "Argo", 2022);
        assertEquals(primeiro.id(), cliente.veiculos().get(0).id());
        assertEquals("DEF5678", cliente.veiculos().get(0).placa());
        assertEquals("Argo", cliente.veiculos().get(0).modelo());
        assertThrows(UnsupportedOperationException.class, () -> cliente.veiculos().clear());
        assertThrows(IllegalArgumentException.class, () -> cliente.incluirVeiculo("DEF5678", "Fiat", "Uno", 2020));
        assertThrows(IllegalArgumentException.class, () -> cliente.atualizarVeiculo(primeiro.id(), "XYZ1A23", "Fiat", "Uno", 2020));
        assertThrows(IllegalArgumentException.class, () -> cliente.atualizarVeiculo(UUID.randomUUID(), "ZZZ1234", "Fiat", "Uno", 2020));
        assertEquals("DEF5678", cliente.veiculos().get(0).placa());
        assertEquals(2, cliente.veiculos().size());
    }

    @Test
    void preparaExclusaoSemMutarRaizEBloqueiaClienteComVeiculo() {
        Cliente cliente = new Cliente("Ana", "52998224725", "contato@example.com", null);
        cliente.validarExclusao();
        Veiculo veiculo = cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 2020);
        assertThrows(IllegalStateException.class, cliente::validarExclusao);
        assertThrows(IllegalArgumentException.class, () -> cliente.prepararExclusaoVeiculo(UUID.randomUUID()));
        Cliente.ExclusaoVeiculo exclusao = cliente.prepararExclusaoVeiculo(veiculo.id());
        assertEquals(cliente.id(), exclusao.clienteId());
        assertEquals(veiculo.id(), exclusao.veiculoId());
        assertTrue(cliente.possuiVeiculo(veiculo.id()));
    }

    @Test
    void rejeitaVeiculoInvalidoSemAlterarVinculo() {
        Cliente cliente = new Cliente("Ana", "52998224725", "contato@example.com", null);
        assertThrows(IllegalArgumentException.class, () -> cliente.incluirVeiculo("ABC-1234", "Fiat", "Uno", 2020));
        assertThrows(IllegalArgumentException.class, () -> cliente.incluirVeiculo("ABC1234", " ", "Uno", 2020));
        assertThrows(IllegalArgumentException.class, () -> cliente.incluirVeiculo("ABC1234", "Fiat", null, 2020));
        assertThrows(IllegalArgumentException.class, () -> cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 0));
        assertTrue(cliente.veiculos().isEmpty());
        Veiculo veiculo = cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 2020);
        assertThrows(IllegalArgumentException.class, () -> cliente.atualizarVeiculo(veiculo.id(), "ABC1234", "Fiat", "", 2022));
        assertEquals("Uno", cliente.veiculos().get(0).modelo());
    }
}
