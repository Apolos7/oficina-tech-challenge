package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.application.ordemservico.ReferenciaPedidoDeCompra;

import java.util.Optional;
import java.util.UUID;

public interface RepositorioItensEstoque {
    Optional<ItemEstoque> buscarPorId(UUID id);
    Optional<ReferenciaPedidoDeCompra> buscarReferenciaDoPedido(UUID pedidoDeCompraId);
    void salvar(ItemEstoque itemEstoque);
}
