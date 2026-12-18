package br.com.fiap.oficina.application.veiculo;

public final class VeiculoNaoEncontradoException extends IllegalArgumentException {
    public VeiculoNaoEncontradoException() {
        super("Veículo não encontrado para o cliente informado");
    }
}
