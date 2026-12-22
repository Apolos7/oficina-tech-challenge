package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.application.notificacao.EventoNotificacaoDaOS;
import br.com.fiap.oficina.application.notificacao.EventoNotificacaoDaOS.Tipo;
import br.com.fiap.oficina.application.port.out.PublicadorDeNotificacoes;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.ServicoDaOS;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class PublicacaoDeNotificacoesDaOrdem {
    private final PublicadorDeNotificacoes publicador;

    public PublicacaoDeNotificacoesDaOrdem(PublicadorDeNotificacoes publicador) {
        this.publicador = publicador;
    }

    EstadoAnterior capturar(OrdemDeServico ordem) {
        Map<UUID, EstadoDoServico> servicos = ordem.servicos().stream().collect(Collectors.toUnmodifiableMap(
                ServicoDaOS::id, servico -> new EstadoDoServico(servico.situacaoOrcamentaria(), servico.situacaoExecucao())));
        return new EstadoAnterior(ordem.status(), servicos);
    }

    void registrarAlteracoes(OrdemDeServico ordem, EstadoAnterior anterior) {
        if (anterior == null) registrarStatus(ordem);
        for (ServicoDaOS servico : ordem.servicos()) {
            EstadoDoServico estadoAnterior = anterior == null ? null : anterior.servicos().get(servico.id());
            if (estadoAnterior == null) {
                publicar(ordem, servico, Tipo.SERVICO_DA_ORDEM_INCLUIDO);
                continue;
            }
            if (estadoAnterior.situacaoOrcamentaria() != servico.situacaoOrcamentaria()) {
                publicar(ordem, servico, Tipo.DECISAO_ORCAMENTARIA_DO_SERVICO);
            }
            if (estadoAnterior.situacaoExecucao() != servico.situacaoExecucao()) {
                if (servico.situacaoExecucao() == ServicoDaOS.SituacaoExecucao.EM_EXECUCAO) {
                    publicar(ordem, servico, Tipo.EXECUCAO_DO_SERVICO_INICIADA);
                } else if (servico.situacaoExecucao() == ServicoDaOS.SituacaoExecucao.CONCLUIDO) {
                    publicar(ordem, servico, Tipo.EXECUCAO_DO_SERVICO_CONCLUIDA);
                }
            }
        }
        if (anterior != null && anterior.status() != ordem.status()) registrarStatus(ordem);
    }

    private void registrarStatus(OrdemDeServico ordem) {
        OrdemDeServico.FormaEncerramento forma = ordem.status() == OrdemDeServico.Status.FINALIZADA
                ? ordem.formaEncerramento() : null;
        publicador.publicarAposConfirmacao(ordem.clienteId(), new EventoNotificacaoDaOS(ordem.id(), null,
                Tipo.STATUS_DA_ORDEM_ALTERADO, ordem.status(), null, null, forma));
    }

    private void publicar(OrdemDeServico ordem, ServicoDaOS servico, Tipo tipo) {
        publicador.publicarAposConfirmacao(ordem.clienteId(), new EventoNotificacaoDaOS(ordem.id(), servico.id(), tipo,
                ordem.status(), servico.situacaoOrcamentaria(), servico.situacaoExecucao(), null));
    }

    record EstadoAnterior(OrdemDeServico.Status status, Map<UUID, EstadoDoServico> servicos) { }
    record EstadoDoServico(ServicoDaOS.SituacaoOrcamentaria situacaoOrcamentaria,
                           ServicoDaOS.SituacaoExecucao situacaoExecucao) { }
}
