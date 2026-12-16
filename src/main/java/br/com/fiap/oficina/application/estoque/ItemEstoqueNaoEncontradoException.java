package br.com.fiap.oficina.application.estoque;

public final class ItemEstoqueNaoEncontradoException extends RuntimeException {
    public ItemEstoqueNaoEncontradoException() {
        super("Item de estoque não encontrado");
    }
}
