package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.application.veiculo.DadosVeiculo;
import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.domain.Veiculo;
import java.util.Optional;
import java.util.UUID;

public interface RepositorioVeiculos {
    Optional<DadosVeiculo> buscarPorPlaca(String placa);
    boolean inserir(Cliente.InclusaoVeiculo inclusao);
    boolean atualizar(UUID clienteId, Veiculo veiculo);
    boolean excluir(Cliente.ExclusaoVeiculo exclusao);
}
