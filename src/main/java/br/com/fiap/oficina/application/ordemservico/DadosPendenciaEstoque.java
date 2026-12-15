package br.com.fiap.oficina.application.ordemservico;

import java.util.UUID;

public record DadosPendenciaEstoque(UUID itemDoServicoId, int quantidade) { }
