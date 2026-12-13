package br.com.fiap.oficina.domain;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public final class Servico {
    private final UUID id;
    private String descricao;
    private BigDecimal preco;

    public Servico(String descricao, BigDecimal preco) {
        this(UUID.randomUUID(), descricao, preco);
    }

    private Servico(UUID id, String descricao, BigDecimal preco) {
        this.id = Objects.requireNonNull(id, "Identificador é obrigatório");
        atualizar(descricao, preco);
    }

    public static Servico restaurar(UUID id, String descricao, BigDecimal preco) {
        return new Servico(id, descricao, preco);
    }

    public UUID id() { return id; }
    public String descricao() { return descricao; }
    public BigDecimal preco() { return preco; }

    public void atualizar(String descricao, BigDecimal preco) {
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("Descrição é obrigatória");
        }
        Objects.requireNonNull(preco, "Preço é obrigatório");
        if (preco.signum() < 0) {
            throw new IllegalArgumentException("Preço não pode ser negativo");
        }
        this.descricao = descricao;
        this.preco = preco;
    }
}
