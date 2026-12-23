package br.com.fiap.oficina.application.notificacao;

import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.ServicoDaOS;
import java.util.UUID;

public record EventoNotificacaoDaOS(UUID ordemId, UUID servicoDaOsId, Tipo tipo,
                                     OrdemDeServico.Status statusOrdem,
                                     ServicoDaOS.SituacaoOrcamentaria situacaoOrcamentaria,
                                     ServicoDaOS.SituacaoExecucao situacaoExecucao,
                                     OrdemDeServico.FormaEncerramento formaEncerramento) {
    public enum Tipo {
        STATUS_DA_ORDEM_ALTERADO,
        SERVICO_DA_ORDEM_INCLUIDO,
        DECISAO_ORCAMENTARIA_DO_SERVICO,
        EXECUCAO_DO_SERVICO_INICIADA,
        EXECUCAO_DO_SERVICO_CONCLUIDA
    }
}
