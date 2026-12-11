package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.domain.Servico;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RepositorioServicos {
    Optional<Servico> buscarPorId(UUID id);
    List<Servico> listar();
    boolean inserir(Servico servico);
    boolean atualizar(Servico servico);
    boolean excluir(UUID id);
}
