package br.com.fiap.oficina.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ServicoTest {
    @Test
    void identificaServicoEPermiteAtualizacao() {
        Servico servico = new Servico("Troca de óleo", new BigDecimal("100.00"));
        var id = servico.id();
        assertNotNull(id);
        assertNotEquals(id, new Servico("Troca de óleo", BigDecimal.ZERO).id());

        servico.atualizar("Revisão", new BigDecimal("150.00"));
        assertEquals(id, servico.id());
        assertEquals("Revisão", servico.descricao());
        assertEquals(new BigDecimal("150.00"), servico.preco());
    }

    @Test
    void rejeitaDadosInvalidosSemAlterarEstado() {
        Servico servico = new Servico("Troca de óleo", new BigDecimal("100.00"));
        assertThrows(IllegalArgumentException.class, () -> servico.atualizar(" ", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> servico.atualizar(null, BigDecimal.ONE));
        assertThrows(NullPointerException.class, () -> servico.atualizar("Revisão", null));
        assertThrows(IllegalArgumentException.class, () -> servico.atualizar("Revisão", BigDecimal.valueOf(-1)));
        assertEquals("Troca de óleo", servico.descricao());
        assertEquals(new BigDecimal("100.00"), servico.preco());
    }

    @Test
    void rejeitaCriacaoInvalidaEAceitaPrecoZero() {
        assertThrows(IllegalArgumentException.class, () -> new Servico("", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> new Servico("Serviço", BigDecimal.valueOf(-1)));
        assertThrows(NullPointerException.class, () -> new Servico("Serviço", null));
        assertEquals(BigDecimal.ZERO, new Servico("Inspeção", BigDecimal.ZERO).preco());
    }
}
