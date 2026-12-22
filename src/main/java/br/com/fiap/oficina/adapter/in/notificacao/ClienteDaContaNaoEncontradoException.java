package br.com.fiap.oficina.adapter.in.notificacao;

final class ClienteDaContaNaoEncontradoException extends RuntimeException {
    ClienteDaContaNaoEncontradoException() {
        super("A conta autenticada não possui um cliente vinculado");
    }
}
