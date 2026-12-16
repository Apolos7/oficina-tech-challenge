package br.com.fiap.oficina.application.cliente;

import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.domain.Cliente;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.mockito.ArgumentCaptor;

class CadastroClientesTest {
    private final RepositorioClientes repositorio = mock(RepositorioClientes.class);
    private final CadastroClientes cadastro = new CadastroClientes(repositorio);

    @Test
    void buscaDocumentoAntesDeValidarERecusaExistente() {
        DadosCliente existente = new DadosCliente(UUID.randomUUID(), "Ana", "12345678900", "ana@example.com", null);
        when(repositorio.buscarPorDocumento("12345678900")).thenReturn(Optional.of(existente));
        assertThrows(DocumentoJaCadastradoException.class,
                () -> cadastro.cadastrar("Ana", "123.456.789-00", "ana@example.com", null));
        verify(repositorio, never()).inserir(any());
        assertEquals(existente, cadastro.consultar("123.456.789-00").orElseThrow());
    }

    @Test
    void rejeitaDocumentoEContatoInvalidosSemSalvar() {
        assertThrows(IllegalArgumentException.class, () -> cadastro.cadastrar("Ana", "11111111111", "ana@example.com", null));
        assertThrows(IllegalArgumentException.class, () -> cadastro.cadastrar("Ana", "52998224725", "invalido", null));
        assertThrows(IllegalArgumentException.class, () -> cadastro.cadastrar("Ana", "52998224725", "ana@example.com", "123"));
        verify(repositorio, never()).inserir(any());
    }

    @Test
    void cadastraComDocumentoNormalizadoETrataDuplicacaoConcorrente() {
        when(repositorio.inserir(any())).thenReturn(true, false);
        DadosCliente criado = cadastro.cadastrar("Ana", "529.982.247-25", "ana@example.com", "71999999999");
        assertEquals("52998224725", criado.documento());
        assertEquals("ana@example.com", criado.email());
        ArgumentCaptor<Cliente> captor = ArgumentCaptor.forClass(Cliente.class);
        verify(repositorio).inserir(captor.capture());
        assertEquals(criado.id(), captor.getValue().id());
        assertEquals(criado.documento(), captor.getValue().documento());
        assertThrows(DocumentoJaCadastradoException.class,
                () -> cadastro.cadastrar("Outra", "52998224725", "outra@example.com", null));
    }

    @Test
    void cadastraCnpjFormatado() {
        when(repositorio.inserir(any())).thenReturn(true);
        DadosCliente criado = cadastro.cadastrar("Oficina", "04.252.011/0001-10", "contato@example.com", null);
        assertEquals("04252011000110", criado.documento());
        verify(repositorio).buscarPorDocumento("04252011000110");
    }

    @Test
    void consultaDocumentoMalformadoSemTransformarEmOutroDocumento() {
        cadastro.consultar("529.982.24725");
        verify(repositorio).buscarPorDocumento("529.982.24725");
    }

    @Test
    void atualizaDadosPreservandoDocumentoERecusaDadosInvalidosSemPersistir() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        when(repositorio.buscarPorId(cliente.id())).thenReturn(Optional.of(cliente));
        when(repositorio.atualizar(any())).thenReturn(true);

        DadosCliente atualizado = cadastro.atualizar(cliente.id(), "Ana Martins", "ana.martins@example.com",
                "71999999999");

        assertEquals(cliente.id(), atualizado.id());
        assertEquals("52998224725", atualizado.documento());
        assertEquals("Ana Martins", atualizado.nome());
        assertEquals("ana.martins@example.com", atualizado.email());
        assertEquals("71999999999", atualizado.telefone());
        assertThrows(IllegalArgumentException.class,
                () -> cadastro.atualizar(cliente.id(), "", "ana@example.com", null));
        assertEquals("Ana Martins", cliente.nome());
        verify(repositorio, times(1)).atualizar(any());
    }
}
