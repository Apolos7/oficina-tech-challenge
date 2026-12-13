package br.com.fiap.oficina.domain;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public final class ReparoAdicional {
    public enum Status { PENDENTE, AUTORIZADO, RECUSADO, EXECUTADO }

    private final UUID id;
    private final UUID servicoId;
    private final String descricao;
    private final BigDecimal valorProposto;
    private Status status = Status.PENDENTE;

    ReparoAdicional(UUID servicoId, String descricao, BigDecimal valorProposto) {
        this.id = UUID.randomUUID();
        this.servicoId = Objects.requireNonNull(servicoId, "Serviço do catálogo é obrigatório");
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("Descrição é obrigatória");
        }
        this.descricao = descricao;
        this.valorProposto = Objects.requireNonNull(valorProposto, "Valor proposto é obrigatório");
        if (valorProposto.signum() < 0) {
            throw new IllegalArgumentException("Valor proposto não pode ser negativo");
        }
    }

    public UUID id() { return id; }
    public UUID servicoId() { return servicoId; }
    public String descricao() { return descricao; }
    public BigDecimal valorProposto() { return valorProposto; }
    public Status status() { return status; }
    public boolean podeSerExecutado() { return status == Status.AUTORIZADO; }
    public boolean elegivelParaCobranca() { return status == Status.AUTORIZADO || status == Status.EXECUTADO; }

    void autorizar() {
        exigirPendente();
        status = Status.AUTORIZADO;
    }

    void recusar() {
        exigirPendente();
        status = Status.RECUSADO;
    }

    void executar() {
        if (!podeSerExecutado()) {
            throw new IllegalStateException("Somente reparo autorizado pode ser executado");
        }
        status = Status.EXECUTADO;
    }

    private void exigirPendente() {
        if (status != Status.PENDENTE) {
            throw new IllegalStateException("Reparo adicional já recebeu uma decisão");
        }
    }
}
