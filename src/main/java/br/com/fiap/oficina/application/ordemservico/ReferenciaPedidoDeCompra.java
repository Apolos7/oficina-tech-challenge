package br.com.fiap.oficina.application.ordemservico;

import java.util.UUID;

public record ReferenciaPedidoDeCompra(UUID itemEstoqueId, UUID itemDoServicoId) { }
