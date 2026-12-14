package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.domain.ItemDoServico;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.PendenciaDeEstoque;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

public final class CoordenacaoEstoqueDaOrdemDeServico implements GestaoItensDaOrdemDeServico {
    private final RepositorioOrdensDeServico ordens;
    private final RepositorioItensEstoque itensEstoque;

    public CoordenacaoEstoqueDaOrdemDeServico(RepositorioOrdensDeServico ordens,
                                               RepositorioItensEstoque itensEstoque) {
        this.ordens = ordens;
        this.itensEstoque = itensEstoque;
    }

    @Override
    @TransacaoDeEscrita
    public DadosItemDoServico adicionar(UUID ordemId, UUID servicoDaOsId, UUID itemEstoqueId,
                                        int quantidade, BigDecimal precoUnitarioAplicado) {
        OrdemDeServico ordem = ordem(ordemId);
        ItemEstoque estoque = estoque(itemEstoqueId);
        ItemDoServico item = ordem.adicionarItem(servicoDaOsId, itemEstoqueId, quantidade, precoUnitarioAplicado);
        if (estoque.quantidadeDisponivel() >= quantidade) {
            estoque.reservar(quantidade);
            ordem.registrarItemReservado(servicoDaOsId, item.id());
            itensEstoque.salvar(estoque);
            ordens.salvar(ordem);
        } else {
            itensEstoque.salvar(estoque);
            ordens.salvar(ordem);
            estoque.registrarPendencia(new PendenciaDeEstoque(item.id(), quantidade));
            itensEstoque.salvar(estoque);
        }
        return new DadosItemDoServico(item.id(), item.itemEstoqueId(), item.quantidade(), item.status());
    }

    @Override
    @TransacaoDeEscrita
    public void cancelar(UUID ordemId, UUID servicoDaOsId, UUID itemDoServicoId) {
        executarEAplicarImpactos(ordemId, ordem -> List.of(ordem.cancelarItem(servicoDaOsId, itemDoServicoId)));
    }

    @Override
    @TransacaoDeEscrita
    public void reprovarOrcamento(UUID ordemId) {
        executarEAplicarImpactos(ordemId, OrdemDeServico::reprovarOrcamento);
    }

    @Override
    @TransacaoDeEscrita
    public void finalizarPeloAtendente(UUID ordemId) {
        executarEAplicarImpactos(ordemId, OrdemDeServico::finalizarPeloAtendente);
    }

    @Override
    @TransacaoDeEscrita
    public void recusarServicoAdicional(UUID ordemId, UUID servicoDaOsId) {
        executarEAplicarImpactos(ordemId, ordem -> ordem.recusarServicoAdicional(servicoDaOsId));
    }

    private void executarEAplicarImpactos(UUID ordemId,
                                         java.util.function.Function<OrdemDeServico, List<ItemDoServico.ImpactoEstoque>> decisao) {
        OrdemDeServico ordem = ordem(ordemId);
        List<ItemDoServico.ImpactoEstoque> impactos = decisao.apply(ordem);
        ordens.salvar(ordem);
        liberarEstoque(impactos);
    }

    private void liberarEstoque(List<ItemDoServico.ImpactoEstoque> impactos) {
        Map<UUID, List<ItemDoServico.ImpactoEstoque>> porEstoque = impactos.stream()
                .collect(Collectors.groupingBy(ItemDoServico.ImpactoEstoque::itemEstoqueId));
        porEstoque.keySet().stream().sorted(Comparator.comparing(UUID::toString)).forEach(itemEstoqueId -> {
            ItemEstoque estoque = estoque(itemEstoqueId);
            for (ItemDoServico.ImpactoEstoque impacto : porEstoque.get(itemEstoqueId)) {
                if (impacto.statusAnterior() == ItemDoServico.Status.RESERVADO) {
                    estoque.devolverReserva(impacto.quantidade());
                } else if (impacto.statusAnterior() == ItemDoServico.Status.PENDENTE) {
                    PendenciaDeEstoque pendencia = estoque.removerPendencia(impacto.itemDoServicoId());
                    if (pendencia.quantidade() != impacto.quantidade()) {
                        throw new IllegalStateException("Quantidade pendente difere do Item do Serviço cancelado");
                    }
                }
            }
            itensEstoque.salvar(estoque);
        });
    }

    private OrdemDeServico ordem(UUID id) {
        return ordens.buscarPorId(Objects.requireNonNull(id, "Ordem de Serviço é obrigatória"))
                .orElseThrow(() -> new IllegalArgumentException("Ordem de Serviço não encontrada"));
    }

    private ItemEstoque estoque(UUID id) {
        return itensEstoque.buscarPorId(Objects.requireNonNull(id, "Item de Estoque é obrigatório"))
                .orElseThrow(() -> new IllegalArgumentException("Item de Estoque não encontrado"));
    }
}
