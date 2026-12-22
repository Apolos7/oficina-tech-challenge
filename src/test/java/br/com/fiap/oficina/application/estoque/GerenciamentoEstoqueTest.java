package br.com.fiap.oficina.application.estoque;

import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.domain.ItemEstoque;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GerenciamentoEstoqueTest {
    private final RepositorioItensEstoque repositorio = mock(RepositorioItensEstoque.class);
    private final GerenciamentoEstoque gestao = new GerenciamentoEstoque(repositorio);

    @Test
    void cadastroCriaItemComSaldoInicialEValidaQuantidade() {
        DadosItemEstoque dados = gestao.cadastrar("Pastilha", ItemEstoque.Tipo.PECA, 3);

        assertEquals("Pastilha", dados.descricao());
        assertEquals(ItemEstoque.Tipo.PECA, dados.tipo());
        assertEquals(3, dados.quantidadeDisponivel());
        verify(repositorio).salvar(any(ItemEstoque.class));
        assertThrows(IllegalArgumentException.class,
                () -> gestao.cadastrar("Pastilha", ItemEstoque.Tipo.PECA, -1));
    }

    @Test
    void consultaListaEAtualizaDescricaoPeloAgregado() {
        UUID id = UUID.randomUUID();
        ItemEstoque item = ItemEstoque.restaurar(id, "Óleo", ItemEstoque.Tipo.INSUMO, 5, List.of(), List.of());
        when(repositorio.buscarPorId(id)).thenReturn(Optional.of(item));
        when(repositorio.buscarParaAtualizacao(id)).thenReturn(Optional.of(item));
        when(repositorio.listar()).thenReturn(List.of(item));

        assertEquals("Óleo", gestao.consultar(id).orElseThrow().descricao());
        assertEquals(1, gestao.listar().size());
        assertEquals("Óleo sintético", gestao.atualizarDescricao(id, "Óleo sintético").descricao());
        assertEquals("Óleo sintético", item.descricao());
        verify(repositorio).salvar(item);
        assertThrows(IllegalArgumentException.class, () -> gestao.atualizarDescricao(id, " "));
    }

    @Test
    void registraEntradaERecusaAlteracaoDeItemInexistente() {
        UUID id = UUID.randomUUID();
        ItemEstoque item = ItemEstoque.restaurar(id, "Óleo", ItemEstoque.Tipo.INSUMO, 5, List.of(), List.of());
        when(repositorio.buscarParaAtualizacao(id)).thenReturn(Optional.of(item));

        assertEquals(7, gestao.registrarEntrada(id, 2).quantidadeDisponivel());
        assertThrows(IllegalArgumentException.class, () -> gestao.registrarEntrada(id, 0));
        assertThrows(ItemEstoqueNaoEncontradoException.class,
                () -> gestao.registrarEntrada(UUID.randomUUID(), 1));
        verify(repositorio, never()).excluir(any());
    }
}
