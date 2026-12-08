package br.com.fiap.oficina.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidacaoPlacaTest {

    @Test
    void aceitaPlacasTradicionais() {
        assertTrue(ValidacaoPlaca.placaValida("ABC1234"));
        assertTrue(ValidacaoPlaca.placaValida("ZZZ0000"));
    }

    @Test
    void aceitaPlacasMercosul() {
        assertTrue(ValidacaoPlaca.placaValida("ABC1D23"));
        assertTrue(ValidacaoPlaca.placaValida("ZZZ9Z99"));
    }

    @Test
    void rejeitaPlacasEmFormatoInvalido() {
        for (String placa : new String[]{"", "ABC123", "ABC12345", "AB11234", "ABC123D",
                "ABC1DD3", "ABCD123", "ABC-1234", "ABC 1D23", "abc1234", "ABC1d23",
                "ÁBC1234", "ABC１２３４", " ABC1234", "ABC1234\n"}) {
            assertFalse(ValidacaoPlaca.placaValida(placa), placa);
        }
        assertFalse(ValidacaoPlaca.placaValida(null));
    }
}
