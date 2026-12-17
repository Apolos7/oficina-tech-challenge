package br.com.fiap.oficina.adapter.in.http;

final class OrdemNaoEncontradaException extends RuntimeException {
    OrdemNaoEncontradaException() { super("Ordem de serviço não encontrada"); }
}
