package br.com.fiap.oficina.application.ordemservico;

public final class RecursoCompraNaoEncontradoException extends IllegalArgumentException {
    public RecursoCompraNaoEncontradoException(String mensagem) { super(mensagem); }
}
