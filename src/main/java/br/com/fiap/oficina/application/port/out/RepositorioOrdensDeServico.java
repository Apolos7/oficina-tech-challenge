package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.application.ordemservico.ReferenciaItemDoServico;

import java.util.Optional;
import java.util.UUID;

public interface RepositorioOrdensDeServico {
    Optional<OrdemDeServico> buscarPorId(UUID id);
    Optional<OrdemDeServico> buscarParaAtualizacao(UUID id);
    Optional<ReferenciaItemDoServico> buscarReferenciaDoItem(UUID itemDoServicoId);
    void salvar(OrdemDeServico ordem);
}
