package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.application.port.in.ConsultaOrcamentoDaOS;
import br.com.fiap.oficina.application.TransacaoDeLeitura;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.domain.OrdemDeServico;

import java.util.Optional;
import java.util.UUID;

public final class ConsultaOrcamentoDaOSHandler implements ConsultaOrcamentoDaOS {
    private final RepositorioOrdensDeServico ordens;

    public ConsultaOrcamentoDaOSHandler(RepositorioOrdensDeServico ordens) {
        this.ordens = ordens;
    }

    @Override
    @TransacaoDeLeitura
    public Optional<DadosOrcamentoDaOS> consultar(UUID ordemId) {
        return ordens.buscarPorId(ordemId).map(this::dados);
    }

    private DadosOrcamentoDaOS dados(OrdemDeServico ordem) {
        var orcamento = ordem.orcamento();
        return new DadosOrcamentoDaOS(ordem.id(), ordem.status(), orcamento.valorAprovado(), orcamento.valorPendente());
    }
}
