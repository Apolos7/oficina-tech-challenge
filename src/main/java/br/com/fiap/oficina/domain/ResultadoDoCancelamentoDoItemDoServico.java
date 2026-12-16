package br.com.fiap.oficina.domain;

import java.util.Objects;
import java.util.UUID;

public record ResultadoDoCancelamentoDoItemDoServico(UUID itemEstoqueId, UUID itemDoServicoId, int quantidade,
                                                      ItemDoServico.Status statusAnterior) {
    public ResultadoDoCancelamentoDoItemDoServico {
        Objects.requireNonNull(itemEstoqueId, "Item de estoque é obrigatório");
        Objects.requireNonNull(itemDoServicoId, "Item do serviço é obrigatório");
        Objects.requireNonNull(statusAnterior, "Status anterior é obrigatório");
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser positiva");
        }
        if (statusAnterior != ItemDoServico.Status.PENDENTE && statusAnterior != ItemDoServico.Status.RESERVADO) {
            throw new IllegalArgumentException("Cancelamento exige item pendente ou reservado");
        }
    }

    public boolean estavaPendente() {
        return statusAnterior == ItemDoServico.Status.PENDENTE;
    }

    public boolean estavaReservado() {
        return statusAnterior == ItemDoServico.Status.RESERVADO;
    }
}
