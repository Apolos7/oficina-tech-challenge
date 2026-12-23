package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.domain.ItemDoServico;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.PendenciaDeEstoque;
import br.com.fiap.oficina.domain.ResultadoDoCancelamentoDoItemDoServico;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class CoordenacaoEstoqueDaOrdemDeServico implements GestaoItensDaOrdemDeServico {
    private final RepositorioOrdensDeServico ordens;
    private final RepositorioItensEstoque itensEstoque;
    private final PublicacaoDeNotificacoesDaOrdem notificacoes;

    public CoordenacaoEstoqueDaOrdemDeServico(RepositorioOrdensDeServico ordens,
                                               RepositorioItensEstoque itensEstoque,
                                               PublicacaoDeNotificacoesDaOrdem notificacoes) {
        this.ordens = ordens;
        this.itensEstoque = itensEstoque;
        this.notificacoes = notificacoes;
    }

    @Override
    @TransacaoDeEscrita
    public DadosItemDoServico adicionar(UUID ordemId, UUID servicoDaOsId, UUID itemEstoqueId,
                                        int quantidade, BigDecimal precoUnitarioAplicado) {
        OrdemDeServico ordem = ordemParaAtualizacao(ordemId);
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
        executarEAplicarConsequenciasDoCancelamento(ordemId,
                ordem -> List.of(ordem.cancelarItem(servicoDaOsId, itemDoServicoId)));
    }

    @Override
    @TransacaoDeEscrita
    public void reprovarOrcamento(UUID ordemId) {
        executarEAplicarConsequenciasDoCancelamento(ordemId, OrdemDeServico::reprovarOrcamento);
    }

    @Override
    @TransacaoDeEscrita
    public void finalizarPeloAtendente(UUID ordemId) {
        executarEAplicarConsequenciasDoCancelamento(ordemId, OrdemDeServico::finalizarPeloAtendente);
    }

    @Override
    @TransacaoDeEscrita
    public void recusarServicoAdicional(UUID ordemId, UUID servicoDaOsId) {
        executarEAplicarConsequenciasDoCancelamento(ordemId, ordem -> ordem.recusarServicoAdicional(servicoDaOsId));
    }

    private void executarEAplicarConsequenciasDoCancelamento(
            UUID ordemId,
            Function<OrdemDeServico, List<ResultadoDoCancelamentoDoItemDoServico>> cancelamento) {
        OrdemDeServico ordem = ordemParaAtualizacao(ordemId);
        var estadoAnterior = notificacoes.capturar(ordem);
        List<ResultadoDoCancelamentoDoItemDoServico> resultados = cancelamento.apply(ordem);
        ordens.salvar(ordem);
        aplicarConsequenciasNoEstoque(resultados);
        notificacoes.registrarAlteracoes(ordem, estadoAnterior);
    }

    private void aplicarConsequenciasNoEstoque(List<ResultadoDoCancelamentoDoItemDoServico> resultados) {
        Map<UUID, List<ResultadoDoCancelamentoDoItemDoServico>> resultadosPorItemEstoque = resultados.stream()
                .collect(Collectors.groupingBy(ResultadoDoCancelamentoDoItemDoServico::itemEstoqueId));
        resultadosPorItemEstoque.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(UUID::toString)))
                .forEach(this::aplicarConsequenciasNoItemEstoque);
    }

    private void aplicarConsequenciasNoItemEstoque(
            Map.Entry<UUID, List<ResultadoDoCancelamentoDoItemDoServico>> grupo) {
        ItemEstoque itemEstoque = estoque(grupo.getKey());
        List<ResultadoDoCancelamentoDoItemDoServico> resultados = grupo.getValue();
        devolverReservas(itemEstoque, resultados);
        removerPendencias(itemEstoque, resultados);
        itensEstoque.salvar(itemEstoque);
    }

    private void devolverReservas(ItemEstoque itemEstoque,
                                  List<ResultadoDoCancelamentoDoItemDoServico> resultados) {
        resultados.stream()
                .filter(ResultadoDoCancelamentoDoItemDoServico::estavaReservado)
                .mapToInt(ResultadoDoCancelamentoDoItemDoServico::quantidade)
                .forEach(itemEstoque::devolverReserva);
    }

    private void removerPendencias(ItemEstoque itemEstoque,
                                   List<ResultadoDoCancelamentoDoItemDoServico> resultados) {
        resultados.stream()
                .filter(ResultadoDoCancelamentoDoItemDoServico::estavaPendente)
                .forEach(resultado -> removerPendencia(itemEstoque, resultado));
    }

    private void removerPendencia(ItemEstoque itemEstoque,
                                 ResultadoDoCancelamentoDoItemDoServico resultado) {
        itemEstoque.removerPendencia(resultado.itemDoServicoId(), resultado.quantidade());
    }

    private OrdemDeServico ordemParaAtualizacao(UUID id) {
        return ordens.buscarParaAtualizacao(Objects.requireNonNull(id, "Ordem de Serviço é obrigatória"))
                .orElseThrow(() -> new IllegalArgumentException("Ordem de Serviço não encontrada"));
    }

    private ItemEstoque estoque(UUID id) {
        return itensEstoque.buscarParaAtualizacao(Objects.requireNonNull(id, "Item de Estoque é obrigatório"))
                .orElseThrow(() -> new IllegalArgumentException("Item de Estoque não encontrado"));
    }
}
