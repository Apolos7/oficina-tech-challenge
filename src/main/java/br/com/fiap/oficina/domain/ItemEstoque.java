package br.com.fiap.oficina.domain;

import java.util.Objects;
import java.util.UUID;

public final class ItemEstoque {
    public enum Tipo { PECA, INSUMO }

    private final UUID id;
    private final Tipo tipo;
    private String descricao;
    private int quantidadeDisponivel;

    public ItemEstoque(String descricao, Tipo tipo) {
        this.id = UUID.randomUUID();
        this.tipo = Objects.requireNonNull(tipo, "Tipo é obrigatório");
        atualizarDescricao(descricao);
    }

    public UUID id() { return id; }
    public Tipo tipo() { return tipo; }
    public String descricao() { return descricao; }
    public int quantidadeDisponivel() { return quantidadeDisponivel; }

    public void atualizarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("Descrição é obrigatória");
        }
        this.descricao = descricao;
    }

    public void registrarEntrada(int quantidade) {
        validarQuantidade(quantidade);
        quantidadeDisponivel = Math.addExact(quantidadeDisponivel, quantidade);
    }

    public void reservar(int quantidade) {
        validarQuantidade(quantidade);
        if (quantidade > quantidadeDisponivel) {
            throw new IllegalStateException("Saldo disponível insuficiente");
        }
        quantidadeDisponivel -= quantidade;
    }

    private static void validarQuantidade(int quantidade) {
        if (quantidade <= 0) throw new IllegalArgumentException("Quantidade deve ser positiva");
    }
}
