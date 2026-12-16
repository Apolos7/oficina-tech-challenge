package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.domain.OrdemDeServico;

import java.util.Optional;
import java.util.UUID;

public interface RepositorioOrdensDeServico {
    Optional<OrdemDeServico> buscarPorId(UUID id);
    void salvar(OrdemDeServico ordem);
}
