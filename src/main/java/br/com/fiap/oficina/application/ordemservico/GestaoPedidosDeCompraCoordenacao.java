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
                .orElseThrow(() -> new RecursoCompraNaoEncontradoException("Item do Serviço não encontrado"));
        OrdemDeServico ordem = ordemParaAtualizacao(referencia.ordemDeServicoId());
        if (!ordem.itemPendenteDeServicoAprovado(itemDoServicoId)) {
            throw new IllegalStateException("Compra exige Item do Serviço pendente e Serviço da OS aprovado");
        }
        ItemEstoque estoque = estoqueParaAtualizacao(referencia.itemEstoqueId());
        PedidoDeCompra pedido = estoque.gerarPedidoDeCompra(itemDoServicoId);
        itensEstoque.salvar(estoque);
        return dados(pedido);
    }

    @Override
    @TransacaoDeLeitura
    public DadosPedidoDeCompra consultarPedido(UUID pedidoDeCompraId) {
        ReferenciaPedidoDeCompra referencia = referenciaPedido(pedidoDeCompraId);
        return dados(estoque(referencia.itemEstoqueId()).consultarPedido(pedidoDeCompraId)
                .orElseThrow(() -> new RecursoCompraNaoEncontradoException("Pedido de Compra não encontrado")));
    }

    @Override
    @TransacaoDeEscrita
    public DadosPedidoDeCompra registrarRecebimento(UUID pedidoDeCompraId) {
        ReferenciaPedidoDeCompra referencia = referenciaPedido(pedidoDeCompraId);
        ReferenciaItemDoServico item = ordens.buscarReferenciaDoItem(referencia.itemDoServicoId())
                .orElseThrow(() -> new IllegalStateException("Item do Serviço do pedido não foi encontrado"));
        OrdemDeServico ordem = ordemParaAtualizacao(item.ordemDeServicoId());
        if (!ordem.itemPendenteDeServicoAprovado(referencia.itemDoServicoId())) {
            throw new IllegalStateException("Recebimento exige Item do Serviço pendente e Serviço da OS aprovado");
        }
        ItemEstoque estoque = estoqueParaAtualizacao(referencia.itemEstoqueId());
        PedidoDeCompra pedido = estoque.registrarRecebimento(pedidoDeCompraId);
        ordem.registrarReservaDePedidoDeCompra(pedido.itemDoServicoId());
        ordens.salvar(ordem);
        itensEstoque.salvar(estoque);
        return dados(pedido);
    }

    private ReferenciaPedidoDeCompra referenciaPedido(UUID id) {
        return itensEstoque.buscarReferenciaDoPedido(Objects.requireNonNull(id, "Pedido de Compra é obrigatório"))
                .orElseThrow(() -> new RecursoCompraNaoEncontradoException("Pedido de Compra não encontrado"));
    }

    private DadosPedidoDeCompra dados(PedidoDeCompra pedido) {
        return new DadosPedidoDeCompra(pedido.id(), pedido.itemDoServicoId(), pedido.quantidade(), pedido.status());
    }

    private OrdemDeServico ordemParaAtualizacao(UUID id) {
        return ordens.buscarParaAtualizacao(id)
                .orElseThrow(() -> new RecursoCompraNaoEncontradoException("Ordem de Serviço não encontrada"));
    }

    private ItemEstoque estoque(UUID id) {
        return itensEstoque.buscarPorId(Objects.requireNonNull(id, "Item de Estoque é obrigatório"))
                .orElseThrow(() -> new RecursoCompraNaoEncontradoException("Item de Estoque não encontrado"));
    }

    private ItemEstoque estoqueParaAtualizacao(UUID id) {
        return itensEstoque.buscarParaAtualizacao(Objects.requireNonNull(id, "Item de Estoque é obrigatório"))
                .orElseThrow(() -> new RecursoCompraNaoEncontradoException("Item de Estoque não encontrado"));
    }
}
