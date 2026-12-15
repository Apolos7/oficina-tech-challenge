package br.com.fiap.oficina.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ItemEstoqueTest {
    @Test
    void identificaItemEAcumulaEntradas() {
        ItemEstoque item = new ItemEstoque("Filtro", ItemEstoque.Tipo.PECA);
        assertNotNull(item.id());
        assertNotEquals(item.id(), new ItemEstoque("Óleo", ItemEstoque.Tipo.INSUMO).id());
        assertEquals(ItemEstoque.Tipo.PECA, item.tipo());
        assertEquals(0, item.quantidadeDisponivel());
        item.registrarEntrada(3);
        item.registrarEntrada(2);
        assertEquals(5, item.quantidadeDisponivel());
        item.atualizarDescricao("Filtro de óleo");
        assertEquals("Filtro de óleo", item.descricao());
    }

    @Test
    void reservaNaoExcedeDisponibilidade() {
        ItemEstoque item = new ItemEstoque("Óleo", ItemEstoque.Tipo.INSUMO);
        item.registrarEntrada(5);
        item.reservar(2);
        assertEquals(3, item.quantidadeDisponivel());
        assertThrows(IllegalStateException.class, () -> item.reservar(4));
        assertEquals(3, item.quantidadeDisponivel());
        item.reservar(3);
        assertEquals(0, item.quantidadeDisponivel());
        assertThrows(IllegalStateException.class, () -> item.reservar(1));
    }

    @Test
    void registraERemovePendenciasPorUuidSemConsumirSaldo() {
        ItemEstoque item = new ItemEstoque("Filtro", ItemEstoque.Tipo.PECA);
        item.registrarEntrada(2);
        UUID itemDoServicoId = UUID.randomUUID();
        PendenciaDeEstoque pendencia = new PendenciaDeEstoque(itemDoServicoId, 4);

        item.registrarPendencia(pendencia);

        assertEquals(2, item.quantidadeDisponivel());
        assertEquals(List.of(pendencia), item.pendencias());
        assertThrows(UnsupportedOperationException.class, () -> item.pendencias().clear());
        assertThrows(IllegalStateException.class,
                () -> item.registrarPendencia(new PendenciaDeEstoque(itemDoServicoId, 1)));
        assertEquals(pendencia, item.removerPendencia(itemDoServicoId));
        assertTrue(item.pendencias().isEmpty());
        assertEquals(2, item.quantidadeDisponivel());
        assertThrows(IllegalArgumentException.class, () -> item.removerPendencia(itemDoServicoId));
    }

    @Test
    void devolveReservaEProtegePendenciasDeDadosInvalidos() {
        ItemEstoque item = new ItemEstoque("Filtro", ItemEstoque.Tipo.PECA);
        UUID itemDoServicoId = UUID.randomUUID();
        item.registrarEntrada(3);
        item.reservar(2);
        item.devolverReserva(1);

        assertEquals(2, item.quantidadeDisponivel());
        assertThrows(IllegalArgumentException.class, () -> item.devolverReserva(0));
        assertThrows(IllegalArgumentException.class, () -> new PendenciaDeEstoque(itemDoServicoId, 0));
        assertThrows(NullPointerException.class, () -> new PendenciaDeEstoque(null, 1));
        assertTrue(item.pendencias().isEmpty());
        assertEquals(2, item.quantidadeDisponivel());
    }

    @Test
    void rejeitaDadosEQuantidadesInvalidosSemAlterarSaldo() {
        assertThrows(IllegalArgumentException.class, () -> new ItemEstoque(" ", ItemEstoque.Tipo.PECA));
        assertThrows(NullPointerException.class, () -> new ItemEstoque("Filtro", null));
        ItemEstoque item = new ItemEstoque("Filtro", ItemEstoque.Tipo.PECA);
        item.registrarEntrada(2);
        assertThrows(IllegalArgumentException.class, () -> item.registrarEntrada(0));
        assertThrows(IllegalArgumentException.class, () -> item.registrarEntrada(-1));
        assertThrows(IllegalArgumentException.class, () -> item.reservar(0));
        assertThrows(IllegalArgumentException.class, () -> item.reservar(-1));
        assertThrows(IllegalArgumentException.class, () -> item.atualizarDescricao(null));
        assertEquals(2, item.quantidadeDisponivel());
        assertEquals("Filtro", item.descricao());
    }

    @Test
    void rejeitaEstouroDeQuantidadeSemAlterarSaldo() {
        ItemEstoque item = new ItemEstoque("Filtro", ItemEstoque.Tipo.PECA);
        item.registrarEntrada(Integer.MAX_VALUE);
        assertThrows(ArithmeticException.class, () -> item.registrarEntrada(1));
        assertEquals(Integer.MAX_VALUE, item.quantidadeDisponivel());
    }
}
