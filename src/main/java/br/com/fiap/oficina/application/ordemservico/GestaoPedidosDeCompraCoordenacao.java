package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.application.port.in.GestaoPedidosDeCompra;
import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.port.out.UnidadeDeTrabalho;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.PedidoDeCompra;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

public final class GestaoPedidosDeCompraCoordenacao implements GestaoPedidosDeCompra {
    private final RepositorioOrdensDeServico ordens;
    private final RepositorioItensEstoque itensEstoque;
    private final UnidadeDeTrabalho unidadeDeTrabalho;

    public GestaoPedidosDeCompraCoordenacao(RepositorioOrdensDeServico ordens,
                                            RepositorioItensEstoque itensEstoque,
                                            UnidadeDeTrabalho unidadeDeTrabalho) {
        this.ordens = ordens;
        this.itensEstoque = itensEstoque;
        this.unidadeDeTrabalho = unidadeDeTrabalho;
    }

    @Override
    public Map<UUID, Integer> consultarPendencias(UUID itemEstoqueId) {
        AtomicReference<Map<UUID, Integer>> resultado = new AtomicReference<>();
        unidadeDeTrabalho.executar(() -> resultado.set(estoque(itemEstoqueId).pendencias()));
        return resultado.get();
    }

    @Override
    public DadosPedidoDeCompra gerar(UUID itemDoServicoId) {
        AtomicReference<DadosPedidoDeCompra> resultado = new AtomicReference<>();
        unidadeDeTrabalho.executar(() -> {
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
            resultado.set(dados(pedido));
        });
        return resultado.get();
    }

    @Override
    public void registrarRecebimento(UUID pedidoDeCompraId) {
        unidadeDeTrabalho.executar(() -> {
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
        });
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
