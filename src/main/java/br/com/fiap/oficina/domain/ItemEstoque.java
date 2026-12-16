package br.com.fiap.oficina.domain;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class ItemEstoque {
    public enum Tipo { PECA, INSUMO }

    private final UUID id;
    private final Tipo tipo;
    private final Map<UUID, PendenciaDeEstoque> pendencias = new HashMap<>();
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
    public List<PendenciaDeEstoque> pendencias() { return List.copyOf(pendencias.values()); }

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

    public void devolverReserva(int quantidade) {
        validarQuantidade(quantidade);
        quantidadeDisponivel = Math.addExact(quantidadeDisponivel, quantidade);
    }

    public void registrarPendencia(PendenciaDeEstoque pendencia) {
        Objects.requireNonNull(pendencia, "Pendência de estoque é obrigatória");
        if (pendencias.putIfAbsent(pendencia.itemDoServicoId(), pendencia) != null) {
            throw new IllegalStateException("Item do serviço já está pendente neste item de estoque");
        }
    }

    public PendenciaDeEstoque removerPendencia(UUID itemDoServicoId) {
        Objects.requireNonNull(itemDoServicoId, "Item do serviço é obrigatório");
        PendenciaDeEstoque pendencia = pendencias.remove(itemDoServicoId);
        if (pendencia == null) {
            throw new IllegalArgumentException("Item do serviço não possui pendência neste item de estoque");
        }
        return pendencia;
    }

    private static void validarQuantidade(int quantidade) {
        if (quantidade <= 0) throw new IllegalArgumentException("Quantidade deve ser positiva");
    }
}
