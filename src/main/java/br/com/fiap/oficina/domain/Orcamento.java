package br.com.fiap.oficina.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public record Orcamento(BigDecimal valorAprovado, BigDecimal valorPendente) {
    public Orcamento {
        Objects.requireNonNull(valorAprovado, "Total aprovado é obrigatório");
        Objects.requireNonNull(valorPendente, "Total pendente é obrigatório");
    }

    static Orcamento calcular(List<ServicoDaOS> servicos) {
        BigDecimal aprovado = BigDecimal.ZERO;
        BigDecimal pendente = BigDecimal.ZERO;
        for (ServicoDaOS servico : servicos) {
            if (servico.estaAprovado()) {
                aprovado = aprovado.add(servico.valorTotal());
            } else if (servico.estaPendente()) {
                pendente = pendente.add(servico.valorTotal());
            }
        }
        return new Orcamento(aprovado, pendente);
    }
}
