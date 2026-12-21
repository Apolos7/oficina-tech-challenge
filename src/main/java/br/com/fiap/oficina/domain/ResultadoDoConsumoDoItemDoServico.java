package br.com.fiap.oficina.domain;

import java.util.Objects;
import java.util.UUID;

public record ResultadoDoConsumoDoItemDoServico(UUID itemEstoqueId, UUID itemDoServicoId, int quantidade) {
    public ResultadoDoConsumoDoItemDoServico {
        Objects.requireNonNull(itemEstoqueId, "Item de estoque é obrigatório");
        Objects.requireNonNull(itemDoServicoId, "Item do serviço é obrigatório");
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser positiva");
        }
    }
}
