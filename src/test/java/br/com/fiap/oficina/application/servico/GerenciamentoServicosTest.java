package br.com.fiap.oficina.application.servico;

import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import br.com.fiap.oficina.domain.Servico;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GerenciamentoServicosTest {
    private final RepositorioServicos repositorio = mock(RepositorioServicos.class);
    private final GerenciamentoServicos gestao = new GerenciamentoServicos(repositorio);

    @Test
    void cadastraServicoComIdentificadorGerado() {
        when(repositorio.inserir(any())).thenReturn(true);

        DadosServico cadastrado = gestao.cadastrar("Alinhamento", new BigDecimal("120.00"));

        assertNotNull(cadastrado.id());
        assertEquals("Alinhamento", cadastrado.descricao());
        assertEquals(new BigDecimal("120.00"), cadastrado.preco());
        verify(repositorio).inserir(argThat(servico -> servico.id().equals(cadastrado.id())));
    }

    @Test
    void consultaEListaServicosComoDadosImutaveis() {
        Servico servico = Servico.restaurar(UUID.randomUUID(), "Alinhamento", new BigDecimal("120.00"));
        when(repositorio.buscarPorId(servico.id())).thenReturn(Optional.of(servico));
        when(repositorio.listar()).thenReturn(List.of(servico));

        assertEquals(new DadosServico(servico.id(), "Alinhamento", new BigDecimal("120.00")),
                gestao.consultar(servico.id()).orElseThrow());
        List<DadosServico> resultado = gestao.listar();
        assertEquals(List.of(new DadosServico(servico.id(), "Alinhamento", new BigDecimal("120.00"))), resultado);
        assertThrows(UnsupportedOperationException.class, () -> resultado.clear());
    }

    @Test
    void atualizaPeloIdPreservandoIdentidade() {
        UUID id = UUID.randomUUID();
        when(repositorio.buscarPorId(id)).thenReturn(Optional.of(
                Servico.restaurar(id, "Alinhamento", new BigDecimal("120.00"))));
        when(repositorio.atualizar(any())).thenReturn(true);

        DadosServico atualizado = gestao.atualizar(id, "Alinhamento 3D", new BigDecimal("180.00"));

        assertEquals(id, atualizado.id());
        assertEquals("Alinhamento 3D", atualizado.descricao());
        assertEquals(new BigDecimal("180.00"), atualizado.preco());
        verify(repositorio).atualizar(argThat(servico -> servico.id().equals(id)
                && servico.descricao().equals("Alinhamento 3D")));
    }

    @Test
    void rejeitaAtualizacaoInvalidaSemPersistirOuAlterarServico() {
        UUID id = UUID.randomUUID();
        Servico servico = Servico.restaurar(id, "Alinhamento", new BigDecimal("120.00"));
        when(repositorio.buscarPorId(id)).thenReturn(Optional.of(servico));

        assertThrows(IllegalArgumentException.class, () -> gestao.atualizar(id, " ", BigDecimal.ONE));
        assertEquals("Alinhamento", servico.descricao());
        assertEquals(new BigDecimal("120.00"), servico.preco());
        verify(repositorio, never()).atualizar(any());
    }

    @Test
    void lancamentosComDescricaoIgualNaoSaoBloqueados() {
        when(repositorio.inserir(any())).thenReturn(true);

        DadosServico primeiro = gestao.cadastrar("Troca de óleo", new BigDecimal("100.00"));
        DadosServico segundo = gestao.cadastrar("Troca de óleo", new BigDecimal("150.00"));

        assertNotEquals(primeiro.id(), segundo.id());
        assertEquals(primeiro.descricao(), segundo.descricao());
    }

    @Test
    void atualizacaoEExclusaoDeIdInexistenteSaoRecusadas() {
        UUID id = UUID.randomUUID();
        when(repositorio.buscarPorId(id)).thenReturn(Optional.empty());
        when(repositorio.excluir(id)).thenReturn(false);

        assertTrue(gestao.consultar(id).isEmpty());
        assertThrows(ServicoNaoEncontradoException.class,
                () -> gestao.atualizar(id, "Alinhamento", BigDecimal.ONE));
        assertThrows(ServicoNaoEncontradoException.class, () -> gestao.excluir(id));
        verify(repositorio, never()).atualizar(any());
    }
}
