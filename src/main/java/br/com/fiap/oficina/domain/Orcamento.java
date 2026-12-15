package br.com.fiap.oficina.domain;

import java.math.BigDecimal;
import java.util.List;

public final class Orcamento {
    public enum Status { AGUARDANDO_APROVACAO, APROVADO, REPROVADO, DECIDIDO_POR_SERVICO }

    private final BigDecimal valorTotal;
    private Status status = Status.AGUARDANDO_APROVACAO;

    private Orcamento(BigDecimal valorTotal) {
        this.valorTotal = valorTotal;
    }

    static Orcamento gerar(List<ServicoDaOS> servicos) {
        BigDecimal total = servicos.stream()
                .filter(servico -> servico.situacaoOrcamentaria() != ServicoDaOS.SituacaoOrcamentaria.RECUSADO)
                .map(ServicoDaOS::valorTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Orcamento(total);
    }

    public BigDecimal valorTotal() { return valorTotal; }
    public Status status() { return status; }

    boolean aprovado() { return status == Status.APROVADO; }

    void aprovar() {
        exigirAguardandoAprovacao();
        status = Status.APROVADO;
    }

    void reprovar() {
        exigirAguardandoAprovacao();
        status = Status.REPROVADO;
    }

    void concluirDecisoesDosServicos() {
        exigirAguardandoAprovacao();
        status = Status.DECIDIDO_POR_SERVICO;
    }

    private void exigirAguardandoAprovacao() {
        if (status != Status.AGUARDANDO_APROVACAO) {
            throw new IllegalStateException("Orçamento já recebeu uma decisão");
        }
    }
}
