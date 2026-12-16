package br.com.fiap.oficina.domain;

import java.util.Objects;
import java.util.UUID;

public final class PedidoDeCompra {
    public enum Status { AGUARDANDO_RECEBIMENTO, RECEBIDO }

    private final UUID id;
    private final UUID itemDoServicoId;
    private final int quantidade;
    private Status status;

    PedidoDeCompra(UUID itemDoServicoId, int quantidade) {
        this(UUID.randomUUID(), itemDoServicoId, quantidade, Status.AGUARDANDO_RECEBIMENTO);
    }

    private PedidoDeCompra(UUID id, UUID itemDoServicoId, int quantidade, Status status) {
        this.id = Objects.requireNonNull(id, "Identificador é obrigatório");
        this.itemDoServicoId = Objects.requireNonNull(itemDoServicoId, "Item do serviço é obrigatório");
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser positiva");
        }
        this.quantidade = quantidade;
        this.status = Objects.requireNonNull(status, "Status é obrigatório");
    }

    public static PedidoDeCompra restaurar(UUID id, UUID itemDoServicoId, int quantidade, Status status) {
        return new PedidoDeCompra(id, itemDoServicoId, quantidade, status);
    }

    public UUID id() { return id; }
    public UUID itemDoServicoId() { return itemDoServicoId; }
    public int quantidade() { return quantidade; }
    public Status status() { return status; }
    boolean estaAguardandoRecebimento() { return status == Status.AGUARDANDO_RECEBIMENTO; }

    void registrarRecebimento() {
        if (status != Status.AGUARDANDO_RECEBIMENTO) {
            throw new IllegalStateException("Pedido de compra já foi recebido");
        }
        status = Status.RECEBIDO;
    }
}
