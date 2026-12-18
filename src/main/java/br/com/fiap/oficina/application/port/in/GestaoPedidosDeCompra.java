package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.ordemservico.DadosPedidoDeCompra;
import br.com.fiap.oficina.application.ordemservico.DadosPendenciaEstoque;

import java.util.List;
import java.util.UUID;

public interface GestaoPedidosDeCompra {
    List<DadosPendenciaEstoque> consultarPendencias(UUID itemEstoqueId);
    DadosPedidoDeCompra gerar(UUID itemDoServicoId);
    DadosPedidoDeCompra consultarPedido(UUID pedidoDeCompraId);
    DadosPedidoDeCompra registrarRecebimento(UUID pedidoDeCompraId);
}
