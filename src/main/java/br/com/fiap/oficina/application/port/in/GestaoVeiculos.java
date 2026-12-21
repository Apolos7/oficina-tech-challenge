package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.veiculo.DadosVeiculo;
import java.util.Optional;
import java.util.UUID;

public interface GestaoVeiculos {
    DadosVeiculo cadastrar(UUID clienteId, String placa, String marca, String modelo, int ano);
    Optional<DadosVeiculo> consultar(String placa);
    DadosVeiculo atualizar(UUID clienteId, UUID veiculoId, String placa, String marca, String modelo, int ano);
    void excluir(UUID clienteId, UUID veiculoId);
}
