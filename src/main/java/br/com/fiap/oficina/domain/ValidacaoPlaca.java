package br.com.fiap.oficina.domain;

/** Validação de placas nos formatos tradicional e Mercosul, sem separadores. */
public final class ValidacaoPlaca {

    private ValidacaoPlaca() {
    }

    public static boolean placaValida(String placa) {
        return placa != null && placa.matches("[A-Z]{3}[0-9](?:[0-9]|[A-Z])[0-9]{2}");
    }
}
