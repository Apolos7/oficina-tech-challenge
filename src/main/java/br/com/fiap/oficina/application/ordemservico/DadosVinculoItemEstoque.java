package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.domain.ItemDoServico;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.ServicoDaOS;

import java.util.UUID;

public record DadosVinculoItemEstoque(UUID ordemServicoId, OrdemDeServico.Status statusOrdem,
                                      UUID servicoDaOsId, UUID servicoId, String descricaoServico, boolean adicional,
                                      ServicoDaOS.SituacaoOrcamentaria situacaoOrcamentaria,
                                      ServicoDaOS.SituacaoExecucao situacaoExecucao,
                                      UUID itemDoServicoId, int quantidade, ItemDoServico.Status statusItem) {
}
