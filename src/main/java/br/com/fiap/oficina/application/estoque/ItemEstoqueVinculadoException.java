package br.com.fiap.oficina.application.estoque;

public final class ItemEstoqueVinculadoException extends RuntimeException {
    public ItemEstoqueVinculadoException() {
        super("Item de estoque possui saldo ou vínculos que impedem a exclusão");
    }
}
