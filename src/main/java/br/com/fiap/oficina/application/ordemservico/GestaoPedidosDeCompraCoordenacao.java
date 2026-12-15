package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.application.port.in.GestaoPedidosDeCompra;
import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.application.TransacaoDeLeitura;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.PedidoDeCompra;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class GestaoPedidosDeCompraCoordenacao implements GestaoPedidosDeCompra {
    private final RepositorioOrdensDeServico ordens;
    private final RepositorioItensEstoque itensEstoque;

    public GestaoPedidosDeCompraCoordenacao(RepositorioOrdensDeServico ordens,
                                            RepositorioItensEstoque itensEstoque) {
        this.ordens = ordens;
        this.itensEstoque = itensEstoque;
    }

    @Override
    @TransacaoDeLeitura
    public List<DadosPendenciaEstoque> consultarPendencias(UUID itemEstoqueId) {
        return estoque(itemEstoqueId).pendencias().stream()
                .map(pendencia -> new DadosPendenciaEstoque(pendencia.itemDoServicoId(), pendencia.quantidade()))
                .toList();
    }

    @Override
    @TransacaoDeEscrita
    public DadosPedidoDeCompra gerar(UUID itemDoServicoId) {
        ReferenciaItemDoServico referencia = ordens.buscarReferenciaDoItem(Objects.requireNonNull(
                        itemDoServicoId, "Item do Serviço é obrigatório"))
                .orElseThrow(() -> new IllegalArgumentException("Item do Serviço não encontrado"));
        OrdemDeServico ordem = ordem(referencia.ordemDeServicoId());
        if (!ordem.itemPendenteDeServicoAprovado(itemDoServicoId)) {
            throw new IllegalStateException("Compra exige Item do Serviço pendente e Serviço da OS aprovado");
        }
        ItemEstoque estoque = estoque(referencia.itemEstoqueId());
        PedidoDeCompra pedido = estoque.gerarPedidoDeCompra(itemDoServicoId);
        itensEstoque.salvar(estoque);
        return dados(pedido);
    }

    @Override
    @TransacaoDeEscrita
    public void registrarRecebimento(UUID pedidoDeCompraId) {
        ReferenciaPedidoDeCompra referencia = itensEstoque.buscarReferenciaDoPedido(Objects.requireNonNull(
                        pedidoDeCompraId, "Pedido de Compra é obrigatório"))
                .orElseThrow(() -> new IllegalArgumentException("Pedido de Compra não encontrado"));
        ReferenciaItemDoServico item = ordens.buscarReferenciaDoItem(referencia.itemDoServicoId())
                .orElseThrow(() -> new IllegalStateException("Item do Serviço do pedido não foi encontrado"));
        OrdemDeServico ordem = ordem(item.ordemDeServicoId());
        if (!ordem.itemPendenteDeServicoAprovado(referencia.itemDoServicoId())) {
            throw new IllegalStateException("Recebimento exige Item do Serviço pendente e Serviço da OS aprovado");
        }
        ItemEstoque estoque = estoque(referencia.itemEstoqueId());
        PedidoDeCompra pedido = estoque.registrarRecebimento(pedidoDeCompraId);
        ordem.registrarReservaDePedidoDeCompra(pedido.itemDoServicoId());
        ordens.salvar(ordem);
        itensEstoque.salvar(estoque);
    }

    private DadosPedidoDeCompra dados(PedidoDeCompra pedido) {
        return new DadosPedidoDeCompra(pedido.id(), pedido.itemDoServicoId(), pedido.quantidade(), pedido.status());
    }

    private OrdemDeServico ordem(UUID id) {
        return ordens.buscarPorId(id).orElseThrow(() -> new IllegalArgumentException("Ordem de Serviço não encontrada"));
    }

    private ItemEstoque estoque(UUID id) {
        return itensEstoque.buscarPorId(Objects.requireNonNull(id, "Item de Estoque é obrigatório"))
                .orElseThrow(() -> new IllegalArgumentException("Item de Estoque não encontrado"));
    }
}
