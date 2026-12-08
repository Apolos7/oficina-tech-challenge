package br.com.fiap.oficina.domain;

/** Retrato imutável de um veículo vinculado a um cliente. */
public record Veiculo(String placa, String marca, String modelo, int ano) {
    public Veiculo {
        if (!ValidacaoPlaca.placaValida(placa)) {
            throw new IllegalArgumentException("Placa inválida");
        }
        if (marca == null || marca.isBlank() || modelo == null || modelo.isBlank()) {
            throw new IllegalArgumentException("Marca e modelo são obrigatórios");
        }
        if (ano <= 0) {
            throw new IllegalArgumentException("Ano deve ser positivo");
        }
    }
}
