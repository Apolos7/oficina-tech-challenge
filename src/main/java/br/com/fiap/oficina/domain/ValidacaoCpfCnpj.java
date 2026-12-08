package br.com.fiap.oficina.domain;

/** Validação de CPF e CNPJ numéricos, com ou sem a pontuação convencional. */
public final class ValidacaoCpfCnpj {

    private ValidacaoCpfCnpj() {
    }

    public static boolean cpfValido(String cpf) {
        if (cpf == null || !cpf.matches("(?:[0-9]{11}|[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2})")) {
            return false;
        }
        String digitos = cpf.replace(".", "").replace("-", "");
        return !todosIguais(digitos)
                && digitoValido(digitos, 9, new int[]{10, 9, 8, 7, 6, 5, 4, 3, 2})
                && digitoValido(digitos, 10, new int[]{11, 10, 9, 8, 7, 6, 5, 4, 3, 2});
    }

    public static boolean cnpjValido(String cnpj) {
        if (cnpj == null || !cnpj.matches("(?:[0-9]{14}|[0-9]{2}\\.[0-9]{3}\\.[0-9]{3}/[0-9]{4}-[0-9]{2})")) {
            return false;
        }
        String digitos = cnpj.replace(".", "").replace("/", "").replace("-", "");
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
