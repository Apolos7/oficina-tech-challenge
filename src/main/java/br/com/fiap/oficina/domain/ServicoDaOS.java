package br.com.fiap.oficina.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class ServicoDaOS {
    public enum SituacaoOrcamentaria { PENDENTE, APROVADO, RECUSADO }
    public enum SituacaoExecucao { NAO_INICIADA, EM_EXECUCAO, CONCLUIDO }

    private final UUID id;
    private final UUID servicoId;
    private final String descricao;
    private final BigDecimal precoAplicado;
    private final boolean adicional;
    private final int rodadaOrcamento;
    private final List<ItemDoServico> itens = new ArrayList<>();
    private SituacaoOrcamentaria situacaoOrcamentaria = SituacaoOrcamentaria.PENDENTE;
    private SituacaoExecucao situacaoExecucao = SituacaoExecucao.NAO_INICIADA;

    ServicoDaOS(UUID servicoId, String descricao, BigDecimal precoAplicado, boolean adicional, int rodadaOrcamento) {
        this.id = UUID.randomUUID();
        this.servicoId = Objects.requireNonNull(servicoId, "Serviço do catálogo é obrigatório");
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("Descrição é obrigatória");
        }
        this.descricao = descricao;
        this.precoAplicado = Objects.requireNonNull(precoAplicado, "Preço aplicado é obrigatório");
        if (precoAplicado.signum() < 0) {
            throw new IllegalArgumentException("Preço aplicado não pode ser negativo");
        }
        this.adicional = adicional;
        if (rodadaOrcamento <= 0) throw new IllegalArgumentException("Rodada do orçamento deve ser positiva");
        this.rodadaOrcamento = rodadaOrcamento;
    }

    public UUID id() { return id; }
    public UUID servicoId() { return servicoId; }
    public String descricao() { return descricao; }
    public BigDecimal precoAplicado() { return precoAplicado; }
    public boolean adicional() { return adicional; }
    public int rodadaOrcamento() { return rodadaOrcamento; }
    public SituacaoOrcamentaria situacaoOrcamentaria() { return situacaoOrcamentaria; }
    public SituacaoExecucao situacaoExecucao() { return situacaoExecucao; }
    public List<ItemDoServico> itens() { return List.copyOf(itens); }

    public BigDecimal valorTotal() {
        return itens.stream()
                .filter(item -> item.status() != ItemDoServico.Status.CANCELADO)
                .map(ItemDoServico::valorTotal)
                .reduce(precoAplicado, BigDecimal::add);
    }

    void aprovar() {
        exigirSituacaoPendente();
        situacaoOrcamentaria = SituacaoOrcamentaria.APROVADO;
    }

    void recusar() {
        exigirSituacaoPendente();
        situacaoOrcamentaria = SituacaoOrcamentaria.RECUSADO;
        cancelarItensPrevistos();
    }

    void iniciarExecucao() {
        if (situacaoOrcamentaria != SituacaoOrcamentaria.APROVADO
                || situacaoExecucao != SituacaoExecucao.NAO_INICIADA) {
            throw new IllegalStateException("Somente serviço aprovado e não iniciado pode ser executado");
        }
        situacaoExecucao = SituacaoExecucao.EM_EXECUCAO;
    }

    void concluirExecucao() {
        if (situacaoOrcamentaria != SituacaoOrcamentaria.APROVADO
                || situacaoExecucao != SituacaoExecucao.EM_EXECUCAO) {
            throw new IllegalStateException("Somente serviço aprovado em execução pode ser concluído");
        }
        situacaoExecucao = SituacaoExecucao.CONCLUIDO;
    }

    ItemDoServico adicionarItem(UUID itemEstoqueId, int quantidade, BigDecimal precoUnitarioAplicado) {
        ItemDoServico item = new ItemDoServico(itemEstoqueId, quantidade, precoUnitarioAplicado);
        itens.add(item);
        return item;
    }

    void excluirItemPrevisto(UUID itemId) {
        ItemDoServico item = item(itemId);
        if (!item.estaPrevisto()) {
            throw new IllegalStateException("Somente item previsto pode ser excluído");
        }
        itens.remove(item);
    }

    void cancelarItensPrevistos() {
        itens.stream().filter(ItemDoServico::estaPrevisto).forEach(ItemDoServico::cancelar);
    }

    private void exigirSituacaoPendente() {
        if (situacaoOrcamentaria != SituacaoOrcamentaria.PENDENTE) {
            throw new IllegalStateException("Serviço da OS já recebeu uma decisão orçamentária");
        }
    }

    ItemDoServico item(UUID itemId) {
        Objects.requireNonNull(itemId, "Item do serviço é obrigatório");
        return itens.stream()
                .filter(item -> item.id().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Item não pertence ao serviço da OS"));
    }
}
