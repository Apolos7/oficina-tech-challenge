package br.com.fiap.oficina.domain;

import java.util.Objects;
import java.util.UUID;

public record PendenciaDeEstoque(UUID itemDoServicoId, int quantidade) {
    public PendenciaDeEstoque {
        Objects.requireNonNull(itemDoServicoId, "Item do serviço é obrigatório");
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser positiva");
        }
    }
}
