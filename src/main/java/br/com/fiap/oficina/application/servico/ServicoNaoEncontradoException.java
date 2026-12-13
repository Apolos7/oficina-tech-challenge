package br.com.fiap.oficina.application.servico;

public class ServicoNaoEncontradoException extends IllegalArgumentException {
    public ServicoNaoEncontradoException() {
        super("Serviço não encontrado");
    }
}
