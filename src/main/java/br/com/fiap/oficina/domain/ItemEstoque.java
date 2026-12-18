package br.com.fiap.oficina.domain;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class ItemEstoque {
    public enum Tipo { PECA, INSUMO }

    private final UUID id;
    private final Tipo tipo;
    private final Map<UUID, PendenciaDeEstoque> pendencias = new HashMap<>();
    private final Map<UUID, PedidoDeCompra> pedidosDeCompra = new HashMap<>();
    private String descricao;
    private int quantidadeDisponivel;

    public ItemEstoque(String descricao, Tipo tipo) {
        this.id = UUID.randomUUID();
        this.tipo = Objects.requireNonNull(tipo, "Tipo é obrigatório");
        atualizarDescricao(descricao);
    }

    private ItemEstoque(UUID id, String descricao, Tipo tipo, int quantidadeDisponivel,
                        List<PendenciaDeEstoque> pendencias, List<PedidoDeCompra> pedidosDeCompra) {
        this.id = Objects.requireNonNull(id, "Identificador é obrigatório");
        this.tipo = Objects.requireNonNull(tipo, "Tipo é obrigatório");
        atualizarDescricao(descricao);
        if (quantidadeDisponivel < 0) throw new IllegalArgumentException("Quantidade disponível não pode ser negativa");
        this.quantidadeDisponivel = quantidadeDisponivel;
        for (PendenciaDeEstoque pendencia : pendencias) {
            if (this.pendencias.putIfAbsent(pendencia.itemDoServicoId(), pendencia) != null) {
                throw new IllegalArgumentException("Pendência de estoque duplicada");
            }
        }
        for (PedidoDeCompra pedido : pedidosDeCompra) {
            if (this.pedidosDeCompra.putIfAbsent(pedido.id(), pedido) != null) {
                throw new IllegalArgumentException("Pedido de compra duplicado");
            }
        }
    }

    public static ItemEstoque restaurar(UUID id, String descricao, Tipo tipo, int quantidadeDisponivel,
                                        List<PendenciaDeEstoque> pendencias, List<PedidoDeCompra> pedidosDeCompra) {
        return new ItemEstoque(id, descricao, tipo, quantidadeDisponivel, List.copyOf(pendencias),
                List.copyOf(pedidosDeCompra));
    }

    public UUID id() { return id; }
    public Tipo tipo() { return tipo; }
    public String descricao() { return descricao; }
    public int quantidadeDisponivel() { return quantidadeDisponivel; }
    public List<PendenciaDeEstoque> pendencias() { return List.copyOf(pendencias.values()); }
    public List<PedidoDeCompra> pedidosDeCompra() { return List.copyOf(pedidosDeCompra.values()); }
    public Optional<PedidoDeCompra> consultarPedido(UUID pedidoId) { return Optional.ofNullable(pedidosDeCompra.get(pedidoId)); }

    public boolean podeSerExcluido() {
        return quantidadeDisponivel == 0 && pendencias.isEmpty() && pedidosDeCompra.isEmpty();
    }

    public PedidoDeCompra gerarPedidoDeCompra(UUID itemDoServicoId) {
        Objects.requireNonNull(itemDoServicoId, "Item do serviço é obrigatório");
        PendenciaDeEstoque pendencia = pendencias.get(itemDoServicoId);
        if (pendencia == null) {
            throw new IllegalStateException("Pedido de compra exige uma pendência de estoque");
        }
        if (pedidosDeCompra.values().stream().anyMatch(pedido -> pedido.itemDoServicoId().equals(itemDoServicoId))) {
            throw new IllegalStateException("Já existe pedido de compra para o Item do Serviço");
        }
        PedidoDeCompra pedido = new PedidoDeCompra(itemDoServicoId, pendencia.quantidade());
        pedidosDeCompra.put(pedido.id(), pedido);
        return pedido;
    }

    public PedidoDeCompra registrarRecebimento(UUID pedidoDeCompraId) {
        PedidoDeCompra pedido = pedidosDeCompra.get(Objects.requireNonNull(pedidoDeCompraId,
                "Pedido de compra é obrigatório"));
        if (pedido == null) throw new IllegalArgumentException("Pedido de compra não pertence ao Item de Estoque");
        if (!pedido.estaAguardandoRecebimento()) {
            throw new IllegalStateException("Pedido de compra já foi recebido");
        }
        PendenciaDeEstoque pendencia = pendencias.get(pedido.itemDoServicoId());
        if (pendencia == null || pendencia.quantidade() != pedido.quantidade()) {
            throw new IllegalStateException("Pedido não corresponde à pendência integral do Item do Serviço");
        }
        registrarEntrada(pedido.quantidade());
        pendencias.remove(pedido.itemDoServicoId());
        reservar(pedido.quantidade());
        pedido.registrarRecebimento();
        return pedido;
    }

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

    public void removerPendencia(UUID itemDoServicoId, int quantidadeEsperada) {
        Objects.requireNonNull(itemDoServicoId, "Item do serviço é obrigatório");
        validarQuantidade(quantidadeEsperada);
        PendenciaDeEstoque pendencia = pendencias.get(itemDoServicoId);
        if (pendencia == null) {
            throw new IllegalArgumentException("Item do serviço não possui pendência neste item de estoque");
        }
        if (pendencia.quantidade() != quantidadeEsperada) {
            throw new IllegalStateException("Quantidade pendente difere do Item do Serviço cancelado");
        }
        pendencias.remove(itemDoServicoId);
    }

    private static void validarQuantidade(int quantidade) {
        if (quantidade <= 0) throw new IllegalArgumentException("Quantidade deve ser positiva");
    }
}
