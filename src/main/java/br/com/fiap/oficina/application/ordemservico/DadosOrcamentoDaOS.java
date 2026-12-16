package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.domain.OrdemDeServico;

import java.math.BigDecimal;
import java.util.UUID;

public record DadosOrcamentoDaOS(UUID ordemId, OrdemDeServico.Status status,
                                 BigDecimal valorAprovado, BigDecimal valorPendente) { }
