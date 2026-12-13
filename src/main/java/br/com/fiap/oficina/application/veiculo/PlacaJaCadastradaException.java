package br.com.fiap.oficina.application.veiculo;

public class PlacaJaCadastradaException extends IllegalArgumentException {
    public PlacaJaCadastradaException() {
        super("Placa já cadastrada");
    }
}
