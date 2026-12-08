package br.com.fiap.oficina.domain;

import java.util.Objects;
import java.util.UUID;

/** Ordem recebida para um veículo pertencente ao cliente informado. */
public final class OrdemDeServico {
    public enum Status { RECEBIDA }
    private final UUID id;
    private final UUID clienteId;
    private final UUID veiculoId;

    private OrdemDeServico(UUID id, UUID clienteId, UUID veiculoId) {
        this.id = id;
        this.clienteId = clienteId;
        this.veiculoId = veiculoId;
    }

    public static OrdemDeServico receber(Cliente cliente, UUID veiculoId) {
        Objects.requireNonNull(cliente, "Cliente é obrigatório");
        Objects.requireNonNull(veiculoId, "Veículo é obrigatório");
        if (!cliente.possuiVeiculo(veiculoId)) {
            throw new IllegalArgumentException("Veículo não vinculado ao cliente");
        }
        return new OrdemDeServico(UUID.randomUUID(), cliente.id(), veiculoId);
    }

    public UUID id() { return id; }
    public UUID clienteId() { return clienteId; }
    public UUID veiculoId() { return veiculoId; }
    public Status status() { return Status.RECEBIDA; }
}
