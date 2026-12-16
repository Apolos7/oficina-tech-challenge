package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.domain.PedidoDeCompra;

import java.util.UUID;

public record DadosPedidoDeCompra(UUID id, UUID itemDoServicoId, int quantidade, PedidoDeCompra.Status status) { }
