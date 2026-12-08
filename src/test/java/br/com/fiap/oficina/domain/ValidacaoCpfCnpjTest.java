package br.com.fiap.oficina.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidacaoCpfCnpjTest {

    @Test
    void aceitaCpfValidoComOuSemPontuacao() {
        assertTrue(ValidacaoCpfCnpj.cpfValido("52998224725"));
        assertTrue(ValidacaoCpfCnpj.cpfValido("529.982.247-25"));
        assertTrue(ValidacaoCpfCnpj.cpfValido("11144477735"));
    }

    @Test
    void rejeitaCpfInvalido() {
        for (String cpf : new String[]{"52998224735", "52998224726", "11111111111", "00000000000",
                "529.982247-25", "5299822472", "529982247250", "5299822472a", " 52998224725", ""}) {
            assertFalse(ValidacaoCpfCnpj.cpfValido(cpf), cpf);
        }
        assertFalse(ValidacaoCpfCnpj.cpfValido(null));
    }

    @Test
    void aceitaCnpjValidoComOuSemPontuacao() {
        assertTrue(ValidacaoCpfCnpj.cnpjValido("11222333000181"));
        assertTrue(ValidacaoCpfCnpj.cnpjValido("11.222.333/0001-81"));
        assertTrue(ValidacaoCpfCnpj.cnpjValido("11444777000161"));
    }

    @Test
    void rejeitaCnpjInvalido() {
        for (String cnpj : new String[]{"11222333000191", "11222333000182", "11111111111111", "00000000000000",
                "11.222333/0001-81", "1122233300018", "112223330001810", "1122233300018a", " 11222333000181", ""}) {
            assertFalse(ValidacaoCpfCnpj.cnpjValido(cnpj), cnpj);
        }
        assertFalse(ValidacaoCpfCnpj.cnpjValido(null));
    }
}
