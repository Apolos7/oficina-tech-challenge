package br.com.fiap.oficina.adapter.in.http;

final class ClienteNaoEncontradoException extends RuntimeException {
    ClienteNaoEncontradoException() {
        super("Cliente não encontrado");
    }
}
