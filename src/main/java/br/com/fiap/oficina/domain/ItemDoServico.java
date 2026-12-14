package br.com.fiap.oficina.domain;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public final class ItemDoServico {
    public enum Status { RESERVADO, PENDENTE, UTILIZADO, CANCELADO }
    public record ImpactoEstoque(UUID itemEstoqueId, UUID itemDoServicoId, int quantidade, Status statusAnterior) { }

    private final UUID id;
    private final UUID itemEstoqueId;
    private final int quantidade;
    private final BigDecimal precoUnitarioAplicado;
    private Status status = Status.PENDENTE;

    ItemDoServico(UUID itemEstoqueId, int quantidade, BigDecimal precoUnitarioAplicado) {
        this(UUID.randomUUID(), itemEstoqueId, quantidade, precoUnitarioAplicado, Status.PENDENTE);
    }

    private ItemDoServico(UUID id, UUID itemEstoqueId, int quantidade, BigDecimal precoUnitarioAplicado, Status status) {
        this.id = Objects.requireNonNull(id, "Identificador é obrigatório");
        this.itemEstoqueId = Objects.requireNonNull(itemEstoqueId, "Item de estoque é obrigatório");
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser positiva");
        }
        this.quantidade = quantidade;
        this.precoUnitarioAplicado = Objects.requireNonNull(precoUnitarioAplicado, "Preço aplicado é obrigatório");
        if (precoUnitarioAplicado.signum() < 0) {
            throw new IllegalArgumentException("Preço aplicado não pode ser negativo");
        }
        this.status = Objects.requireNonNull(status, "Status é obrigatório");
    }

    public static ItemDoServico restaurar(UUID id, UUID itemEstoqueId, int quantidade,
                                          BigDecimal precoUnitarioAplicado, Status status) {
        return new ItemDoServico(id, itemEstoqueId, quantidade, precoUnitarioAplicado, status);
    }

    public UUID id() { return id; }
    public UUID itemEstoqueId() { return itemEstoqueId; }
    public int quantidade() { return quantidade; }
    public BigDecimal precoUnitarioAplicado() { return precoUnitarioAplicado; }
    public BigDecimal valorTotal() { return precoUnitarioAplicado.multiply(BigDecimal.valueOf(quantidade)); }
    public Status status() { return status; }
    boolean estaCancelado() { return status == Status.CANCELADO; }
    boolean estaPendente() { return status == Status.PENDENTE; }
    boolean estaReservado() { return status == Status.RESERVADO; }

    void registrarReserva() {
        exigirStatus(Status.PENDENTE);
        status = Status.RESERVADO;
    }

    void utilizar() {
        exigirStatus(Status.RESERVADO);
        status = Status.UTILIZADO;
    }

    ImpactoEstoque cancelar() {
        if (status != Status.PENDENTE && status != Status.RESERVADO) {
            throw new IllegalStateException("Somente item pendente ou reservado pode ser cancelado");
        }
        Status anterior = status;
        status = Status.CANCELADO;
        return new ImpactoEstoque(itemEstoqueId, id, quantidade, anterior);
    }

    private void exigirStatus(Status esperado) {
        if (status != esperado) {
            throw new IllegalStateException("Transição inválida para o item do serviço");
        }
    }
}
