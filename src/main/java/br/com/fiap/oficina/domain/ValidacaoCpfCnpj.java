package br.com.fiap.oficina.domain;

/** Validação de CPF e CNPJ numéricos, com ou sem a pontuação convencional. */
public final class ValidacaoCpfCnpj {

    private static final String CPF_FORMATADO = "[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2}";
    private static final String CNPJ_FORMATADO = "[0-9]{2}\\.[0-9]{3}\\.[0-9]{3}/[0-9]{4}-[0-9]{2}";

    private ValidacaoCpfCnpj() {
    }

    /** Prepara uma chave de busca sem validar os dígitos verificadores. */
    public static String normalizarParaBusca(String documento) {
        if (documento == null) return "";
        if (documento.matches(CPF_FORMATADO) || documento.matches(CNPJ_FORMATADO)) {
            return documento.replace(".", "").replace("/", "").replace("-", "");
        }
        return documento;
    }

    public static boolean cpfValido(String cpf) {
        if (cpf == null || !(cpf.matches("[0-9]{11}") || cpf.matches(CPF_FORMATADO))) {
            return false;
        }
        String digitos = normalizarParaBusca(cpf);
        return !todosIguais(digitos)
                && digitoValido(digitos, 9, new int[]{10, 9, 8, 7, 6, 5, 4, 3, 2})
                && digitoValido(digitos, 10, new int[]{11, 10, 9, 8, 7, 6, 5, 4, 3, 2});
    }

    public static boolean cnpjValido(String cnpj) {
        if (cnpj == null || !(cnpj.matches("[0-9]{14}") || cnpj.matches(CNPJ_FORMATADO))) {
            return false;
        }
        String digitos = normalizarParaBusca(cnpj);
        return !todosIguais(digitos)
                && digitoValido(digitos, 12, new int[]{5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2})
                && digitoValido(digitos, 13, new int[]{6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2});
    }

    private static boolean todosIguais(String digitos) {
        return digitos.chars().allMatch(digito -> digito == digitos.charAt(0));
    }

    private static boolean digitoValido(String digitos, int posicao, int[] pesos) {
        int soma = 0;
        for (int i = 0; i < pesos.length; i++) {
            soma += (digitos.charAt(i) - '0') * pesos[i];
        }
        int resto = soma % 11;
        int esperado = resto < 2 ? 0 : 11 - resto;
        return digitos.charAt(posicao) - '0' == esperado;
    }
}
