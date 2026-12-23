package br.com.fiap.oficina.application.servico;

import java.math.BigDecimal;
import java.util.UUID;

public record TempoMedioServico(UUID servicoId, long quantidadeExecucoes, BigDecimal mediaSegundos) { }
