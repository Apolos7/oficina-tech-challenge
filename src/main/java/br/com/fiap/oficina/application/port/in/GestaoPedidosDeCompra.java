package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.ordemservico.DadosPedidoDeCompra;

import java.util.Map;
import java.util.UUID;

public interface GestaoPedidosDeCompra {
    Map<UUID, Integer> consultarPendencias(UUID itemEstoqueId);
    DadosPedidoDeCompra gerar(UUID itemDoServicoId);
    void registrarRecebimento(UUID pedidoDeCompraId);
}
