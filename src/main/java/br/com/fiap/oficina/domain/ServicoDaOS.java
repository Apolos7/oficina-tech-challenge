package br.com.fiap.oficina.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class ServicoDaOS {
    public enum SituacaoOrcamentaria { PENDENTE, APROVADO, RECUSADO }
    public enum SituacaoExecucao { NAO_INICIADO, EM_EXECUCAO, CONCLUIDO }

    private final UUID id;
    private final UUID servicoId;
    private final String descricao;
    private final BigDecimal precoAplicado;
    private final boolean adicional;
    private final List<ItemDoServico> itens = new ArrayList<>();
    private SituacaoOrcamentaria situacaoOrcamentaria = SituacaoOrcamentaria.PENDENTE;
    private SituacaoExecucao situacaoExecucao = SituacaoExecucao.NAO_INICIADO;
    private Instant iniciadoEm;
    private Instant concluidoEm;

    ServicoDaOS(UUID servicoId, String descricao, BigDecimal precoAplicado, boolean adicional) {
        this(UUID.randomUUID(), servicoId, descricao, precoAplicado, adicional,
                SituacaoOrcamentaria.PENDENTE, SituacaoExecucao.NAO_INICIADO, List.of(), null, null);
    }

    private ServicoDaOS(UUID id, UUID servicoId, String descricao, BigDecimal precoAplicado, boolean adicional,
                        SituacaoOrcamentaria situacaoOrcamentaria, SituacaoExecucao situacaoExecucao,
                        List<ItemDoServico> itens, Instant iniciadoEm, Instant concluidoEm) {
        this.id = Objects.requireNonNull(id, "Identificador é obrigatório");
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
        this.situacaoOrcamentaria = Objects.requireNonNull(situacaoOrcamentaria, "Situação orçamentária é obrigatória");
        this.situacaoExecucao = Objects.requireNonNull(situacaoExecucao, "Situação de execução é obrigatória");
        this.itens.addAll(itens);
        if (iniciadoEm != null && concluidoEm != null && concluidoEm.isBefore(iniciadoEm)) {
            throw new IllegalArgumentException("Conclusão não pode anteceder o início");
        }
        this.iniciadoEm = iniciadoEm;
        this.concluidoEm = concluidoEm;
    }

    public static ServicoDaOS restaurar(UUID id, UUID servicoId, String descricao, BigDecimal precoAplicado,
                                        boolean adicional, SituacaoOrcamentaria situacaoOrcamentaria,
                                        SituacaoExecucao situacaoExecucao, List<ItemDoServico> itens,
                                        Instant iniciadoEm, Instant concluidoEm) {
        return new ServicoDaOS(id, servicoId, descricao, precoAplicado, adicional,
                situacaoOrcamentaria, situacaoExecucao, itens, iniciadoEm, concluidoEm);
    }

    public UUID id() { return id; }
    public UUID servicoId() { return servicoId; }
    public String descricao() { return descricao; }
    public BigDecimal precoAplicado() { return precoAplicado; }
    public boolean adicional() { return adicional; }
    public SituacaoOrcamentaria situacaoOrcamentaria() { return situacaoOrcamentaria; }
    public boolean estaAprovado() { return situacaoOrcamentaria == SituacaoOrcamentaria.APROVADO; }
    public boolean estaPendente() { return situacaoOrcamentaria == SituacaoOrcamentaria.PENDENTE; }
    public SituacaoExecucao situacaoExecucao() { return situacaoExecucao; }
    public Instant iniciadoEm() { return iniciadoEm; }
    public Instant concluidoEm() { return concluidoEm; }
    public boolean estaConcluido() { return situacaoExecucao == SituacaoExecucao.CONCLUIDO; }
    public List<ItemDoServico> itens() { return List.copyOf(itens); }

    BigDecimal valorTotal() {
        return itens.stream()
                .filter(item -> !item.estaCancelado())
                .map(ItemDoServico::valorTotal)
                .reduce(precoAplicado, BigDecimal::add);
    }

    void aprovarOrcamento() {
        exigirSituacaoOrcamentaria(SituacaoOrcamentaria.PENDENTE);
        situacaoOrcamentaria = SituacaoOrcamentaria.APROVADO;
    }

    void recusarOrcamento() {
        exigirSituacaoOrcamentaria(SituacaoOrcamentaria.PENDENTE);
        situacaoOrcamentaria = SituacaoOrcamentaria.RECUSADO;
    }

    void iniciarExecucao(Instant instante) {
        if (!estaAprovado() || situacaoExecucao != SituacaoExecucao.NAO_INICIADO) {
            throw new IllegalStateException("Somente serviço aprovado pode iniciar execução");
        }
        exigirItensReservados();
        iniciadoEm = Objects.requireNonNull(instante, "Instante de início é obrigatório");
        situacaoExecucao = SituacaoExecucao.EM_EXECUCAO;
    }

    void concluirExecucao(Instant instante) {
        if (!estaAprovado() || situacaoExecucao != SituacaoExecucao.EM_EXECUCAO) {
            throw new IllegalStateException("Somente serviço aprovado em execução pode ser concluído");
        }
        exigirItensReservados();
        Objects.requireNonNull(instante, "Instante de conclusão é obrigatório");
        if (iniciadoEm != null && instante.isBefore(iniciadoEm)) {
            throw new IllegalArgumentException("Conclusão não pode anteceder o início");
        }
        concluidoEm = instante;
        situacaoExecucao = SituacaoExecucao.CONCLUIDO;
    }

    private void exigirItensReservados() {
        if (itens.stream().anyMatch(ItemDoServico::estaPendente)) {
            throw new IllegalStateException("Serviço depende de item de estoque ainda não reservado");
        }
    }

    void reservarItem(UUID itemId) {
        item(itemId).registrarReserva();
    }

    void utilizarItem(UUID itemId) {
        if (situacaoExecucao != SituacaoExecucao.EM_EXECUCAO) {
            throw new IllegalStateException("Item só pode ser utilizado durante execução do serviço");
        }
        item(itemId).utilizar();
    }

    ItemDoServico adicionarItem(UUID itemEstoqueId, int quantidade, BigDecimal precoUnitarioAplicado) {
        ItemDoServico item = new ItemDoServico(itemEstoqueId, quantidade, precoUnitarioAplicado);
        itens.add(item);
        return item;
    }

    ResultadoDoCancelamentoDoItemDoServico cancelarItem(UUID itemId) {
        ItemDoServico item = item(itemId);
        return item.cancelar();
    }

    List<ResultadoDoCancelamentoDoItemDoServico> cancelarItensAtivos() {
        return itens.stream()
                .filter(item -> item.estaPendente() || item.estaReservado())
                .map(ItemDoServico::cancelar)
                .toList();
    }

    ItemDoServico item(UUID itemId) {
        Objects.requireNonNull(itemId, "Item do serviço é obrigatório");
        return itens.stream()
                .filter(item -> item.id().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Item não pertence ao serviço da OS"));
    }

    boolean possuiItem(UUID itemId) {
        return itens.stream().anyMatch(item -> item.id().equals(itemId));
    }

    boolean itemPendente(UUID itemId) {
        return item(itemId).estaPendente();
    }

    private void exigirSituacaoOrcamentaria(SituacaoOrcamentaria esperada) {
        if (situacaoOrcamentaria != esperada) {
            throw new IllegalStateException("O serviço já recebeu uma decisão de orçamento");
        }
    }
}
