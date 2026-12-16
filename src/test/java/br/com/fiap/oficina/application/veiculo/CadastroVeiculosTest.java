package br.com.fiap.oficina.application.veiculo;

import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.application.port.out.RepositorioVeiculos;
import br.com.fiap.oficina.domain.Cliente;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CadastroVeiculosTest {
    private final RepositorioClientes clientes = mock(RepositorioClientes.class);
    private final RepositorioVeiculos veiculos = mock(RepositorioVeiculos.class);
    private final CadastroVeiculos cadastro = new CadastroVeiculos(clientes, veiculos);
    private final Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);

    @Test
    void buscaAntesDeValidarERecusaPlacaExistente() {
        DadosVeiculo existente = new DadosVeiculo(UUID.randomUUID(), cliente.id(), "invalida", "Fiat", "Uno", 2020);
        when(veiculos.buscarPorPlaca("invalida")).thenReturn(Optional.of(existente));
        assertThrows(PlacaJaCadastradaException.class,
                () -> cadastro.cadastrar(cliente.id(), "invalida", "", "", 0));
        assertEquals(existente, cadastro.consultar("invalida").orElseThrow());
        verifyNoInteractions(clientes);
        verify(veiculos, never()).inserir(any());
    }

    @Test
    void recusaPlacaIncluidaEntreBuscaECargaDoCliente() {
        cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 2020);
        when(veiculos.buscarPorPlaca("ABC1234")).thenReturn(Optional.empty());
        when(clientes.buscarPorId(cliente.id())).thenReturn(Optional.of(cliente));
        assertThrows(PlacaJaCadastradaException.class,
                () -> cadastro.cadastrar(cliente.id(), "ABC1234", "", "", 0));
        verify(veiculos, never()).inserir(any());
        assertEquals(1, cliente.veiculos().size());
    }

    @Test
    void cadastraPelaRaizETrataDuplicidadeConcorrente() {
        when(clientes.buscarPorId(cliente.id())).thenReturn(Optional.of(cliente));
        when(veiculos.inserir(any())).thenReturn(true, false);
        DadosVeiculo criado = cadastro.cadastrar(cliente.id(), "ABC1234", "Fiat", "Uno", 2020);
        assertFalse(cliente.possuiVeiculo(criado.id()));
        var captor = org.mockito.ArgumentCaptor.forClass(Cliente.InclusaoVeiculo.class);
        verify(veiculos).inserir(captor.capture());
        assertEquals(cliente.id(), captor.getValue().clienteId());
        assertEquals(criado.id(), captor.getValue().veiculo().id());
        assertThrows(PlacaJaCadastradaException.class,
                () -> cadastro.cadastrar(cliente.id(), "DEF1234", "Fiat", "Uno", 2020));
        assertTrue(cliente.veiculos().isEmpty());
    }

    @Test
    void falhaDePersistenciaNaoAlteraAgregadoCarregado() {
        when(clientes.buscarPorId(cliente.id())).thenReturn(Optional.of(cliente));
        when(veiculos.inserir(any())).thenThrow(new IllegalStateException("Falha"));
        assertThrows(IllegalStateException.class,
                () -> cadastro.cadastrar(cliente.id(), "ABC1234", "Fiat", "Uno", 2020));
        assertTrue(cliente.veiculos().isEmpty());
    }

    @Test
    void rejeitaClienteInexistenteEDadosInvalidos() {
        UUID inexistente = UUID.randomUUID();
        assertThrows(ClienteNaoEncontradoException.class,
                () -> cadastro.cadastrar(inexistente, "ABC1234", "Fiat", "Uno", 2020));
        when(clientes.buscarPorId(cliente.id())).thenReturn(Optional.of(cliente));
        assertThrows(IllegalArgumentException.class,
                () -> cadastro.cadastrar(cliente.id(), "abc1234", "Fiat", "Uno", 2020));
        assertThrows(IllegalArgumentException.class,
                () -> cadastro.cadastrar(cliente.id(), "ABC1234", "", "Uno", 2020));
        assertThrows(IllegalArgumentException.class,
                () -> cadastro.cadastrar(cliente.id(), "ABC1234", "Fiat", "Uno", 0));
        assertFalse(cliente.possuiVeiculos());
        assertTrue(cadastro.consultar("ABC1234").isEmpty());
        verify(veiculos, never()).inserir(any());
    }

    @Test
    void atualizaVeiculoPorMeioDaRaizDoCliente() {
        var veiculo = cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 2020);
        when(clientes.buscarPorId(cliente.id())).thenReturn(Optional.of(cliente));
        when(veiculos.buscarPorPlaca("DEF1A23")).thenReturn(Optional.empty());
        when(veiculos.atualizar(any())).thenReturn(true);

        DadosVeiculo atualizado = cadastro.atualizar(cliente.id(), veiculo.id(), "DEF1A23", "Ford", "Ka", 2021);

        assertEquals(veiculo.id(), atualizado.id());
        assertEquals(cliente.id(), atualizado.clienteId());
        assertEquals("DEF1A23", atualizado.placa());
        assertEquals("Ford", atualizado.marca());
        assertEquals("Ka", atualizado.modelo());
        assertEquals(2021, atualizado.ano());
        assertEquals("ABC1234", cliente.veiculos().getFirst().placa());
        verify(veiculos).atualizar(argThat(atualizacao -> atualizacao.clienteId().equals(cliente.id())
                && atualizacao.veiculo().id().equals(veiculo.id())
                && atualizacao.veiculo().placa().equals("DEF1A23")));
    }
}
