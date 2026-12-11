package br.com.fiap.oficina.application.servico;

import java.math.BigDecimal;
import java.util.UUID;

public record DadosServico(UUID id, String descricao, BigDecimal preco) { }
