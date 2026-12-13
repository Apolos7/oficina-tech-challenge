package br.com.fiap.oficina.application.veiculo;

public class ClienteNaoEncontradoException extends IllegalArgumentException {
    public ClienteNaoEncontradoException() {
        super("Cliente não encontrado");
    }
}
