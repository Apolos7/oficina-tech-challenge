package br.com.fiap.oficina.application.veiculo;

public final class VeiculoNaoEncontradoException extends RuntimeException {
    public VeiculoNaoEncontradoException() {
        super("Veículo não encontrado para o cliente informado");
    }
}
