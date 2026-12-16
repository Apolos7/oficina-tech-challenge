package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.application.veiculo.DadosVeiculo;
import br.com.fiap.oficina.domain.Cliente;
import java.util.Optional;

public interface RepositorioVeiculos {
    Optional<DadosVeiculo> buscarPorPlaca(String placa);
    boolean inserir(Cliente.InclusaoVeiculo inclusao);
    boolean atualizar(Cliente.AtualizacaoVeiculo atualizacao);
}
