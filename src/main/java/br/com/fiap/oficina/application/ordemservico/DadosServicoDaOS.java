package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.domain.ServicoDaOS;
import java.math.BigDecimal;
import java.util.UUID;

public record DadosServicoDaOS(UUID id, UUID servicoId, String descricao, BigDecimal precoAplicado,
                               boolean adicional, ServicoDaOS.SituacaoOrcamentaria situacaoOrcamentaria) { }
