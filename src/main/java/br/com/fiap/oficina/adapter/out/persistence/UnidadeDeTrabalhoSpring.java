package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.UnidadeDeTrabalho;
import org.springframework.transaction.support.TransactionTemplate;

public final class UnidadeDeTrabalhoSpring implements UnidadeDeTrabalho {
    private final TransactionTemplate transacoes;

    public UnidadeDeTrabalhoSpring(TransactionTemplate transacoes) {
        this.transacoes = transacoes;
    }

    @Override
    public void executar(Runnable operacao) {
        transacoes.executeWithoutResult(status -> operacao.run());
    }
}
