package br.com.fiap.oficina.domain;

import java.util.Objects;
import java.util.UUID;

/** Entidade imutável; alterações passam pelo cliente. */
public final class Veiculo {
    private final UUID id;
    private final String placa, marca, modelo;
    private final int ano;

    Veiculo(UUID id, String placa, String marca, String modelo, int ano) {
        this.id = Objects.requireNonNull(id, "ID é obrigatório");
        if (!ValidacaoPlaca.placaValida(placa)) throw new IllegalArgumentException("Placa inválida");
        if (marca == null || marca.isBlank() || modelo == null || modelo.isBlank())
            throw new IllegalArgumentException("Marca e modelo são obrigatórios");
        if (ano <= 0) throw new IllegalArgumentException("Ano deve ser positivo");
        this.placa = placa;
        this.marca = marca;
        this.modelo = modelo;
        this.ano = ano;
    }

    public UUID id() { return id; }
    public String placa() { return placa; }
    public String marca() { return marca; }
    public String modelo() { return modelo; }
    public int ano() { return ano; }
}
