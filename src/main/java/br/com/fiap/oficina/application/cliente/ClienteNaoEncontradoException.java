package br.com.fiap.oficina.application.cliente;

public final class ClienteNaoEncontradoException extends RuntimeException {
    public ClienteNaoEncontradoException() {
        super("Cliente não encontrado");
    }
}
