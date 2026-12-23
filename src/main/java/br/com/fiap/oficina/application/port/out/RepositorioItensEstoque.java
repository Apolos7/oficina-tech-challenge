package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.application.ordemservico.ReferenciaPedidoDeCompra;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface RepositorioItensEstoque {
    Optional<ItemEstoque> buscarPorId(UUID id);
    Optional<ItemEstoque> buscarParaAtualizacao(UUID id);
    List<ItemEstoque> listar();
    Optional<ReferenciaPedidoDeCompra> buscarReferenciaDoPedido(UUID pedidoDeCompraId);
    void salvar(ItemEstoque itemEstoque);
    boolean excluir(UUID id);
}
