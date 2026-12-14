package br.com.fiap.oficina.domain;

import java.util.Objects;
import java.util.UUID;
import java.math.BigDecimal;

public final class ItemDoServico {
    public enum Status { PREVISTO, RESERVADO, UTILIZADO, CANCELADO }

    private final UUID id;
    private final UUID itemEstoqueId;
    private final int quantidade;
    private final BigDecimal precoUnitarioAplicado;
    private Status status = Status.PREVISTO;

    ItemDoServico(UUID itemEstoqueId, int quantidade, BigDecimal precoUnitarioAplicado) {
        this.id = UUID.randomUUID();
        this.itemEstoqueId = Objects.requireNonNull(itemEstoqueId, "Item de estoque é obrigatório");
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser positiva");
        }
        this.quantidade = quantidade;
        this.precoUnitarioAplicado = Objects.requireNonNull(precoUnitarioAplicado, "Preço aplicado é obrigatório");
        if (precoUnitarioAplicado.signum() < 0) {
            throw new IllegalArgumentException("Preço aplicado não pode ser negativo");
        }
    }

    public UUID id() { return id; }
    public UUID itemEstoqueId() { return itemEstoqueId; }
    public int quantidade() { return quantidade; }
    public BigDecimal precoUnitarioAplicado() { return precoUnitarioAplicado; }
    public BigDecimal valorTotal() { return precoUnitarioAplicado.multiply(BigDecimal.valueOf(quantidade)); }
    public Status status() { return status; }
    boolean estaPrevisto() { return status == Status.PREVISTO; }
    boolean estaCancelado() { return status == Status.CANCELADO; }

    void reservar() {
        exigirStatus(Status.PREVISTO);
        status = Status.RESERVADO;
    }

    void utilizar() {
        exigirStatus(Status.RESERVADO);
        status = Status.UTILIZADO;
    }

    void cancelar() {
        exigirStatus(Status.PREVISTO);
        status = Status.CANCELADO;
    }

    private void exigirStatus(Status esperado) {
        if (status != esperado) {
            throw new IllegalStateException("Transição inválida para o item do serviço");
        }
    }
}
