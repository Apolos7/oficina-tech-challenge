package br.com.fiap.oficina.application.veiculo;

import br.com.fiap.oficina.application.port.in.GestaoVeiculos;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.application.port.out.RepositorioVeiculos;
import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.application.TransacaoDeLeitura;
import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.domain.Veiculo;
import java.util.Optional;
import java.util.UUID;

public final class CadastroVeiculos implements GestaoVeiculos {
    private final RepositorioClientes clientes;
    private final RepositorioVeiculos veiculos;

    public CadastroVeiculos(RepositorioClientes clientes, RepositorioVeiculos veiculos) {
        this.clientes = clientes;
        this.veiculos = veiculos;
    }

    @TransacaoDeEscrita
    public DadosVeiculo cadastrar(UUID clienteId, String placa, String marca, String modelo, int ano) {
        if (veiculos.buscarPorPlaca(placa).isPresent()) {
            throw new PlacaJaCadastradaException();
        }
        Cliente cliente = clientes.buscarPorId(clienteId).orElseThrow(ClienteNaoEncontradoException::new);
        if (cliente.possuiPlaca(placa)) {
            throw new PlacaJaCadastradaException();
        }
        Cliente.InclusaoVeiculo inclusao = cliente.prepararInclusaoVeiculo(placa, marca, modelo, ano);
        Veiculo veiculo = inclusao.veiculo();
        if (!veiculos.inserir(inclusao)) {
            throw new PlacaJaCadastradaException();
        }
        return new DadosVeiculo(veiculo.id(), clienteId, veiculo.placa(), veiculo.marca(), veiculo.modelo(),
                veiculo.ano());
    }

    @TransacaoDeLeitura
    public Optional<DadosVeiculo> consultar(String placa) {
        return veiculos.buscarPorPlaca(placa);
    }

    @TransacaoDeEscrita
    public DadosVeiculo atualizar(UUID clienteId, UUID veiculoId, String placa, String marca, String modelo, int ano) {
        Cliente cliente = clientes.buscarPorId(clienteId).orElseThrow(ClienteNaoEncontradoException::new);
        if (!cliente.possuiVeiculo(veiculoId)) {
            throw new VeiculoNaoEncontradoException();
        }
        if (cliente.possuiPlacaEmOutroVeiculo(placa, veiculoId)) {
            throw new PlacaJaCadastradaException();
        }
        Veiculo atualizado = cliente.atualizarVeiculo(veiculoId, placa, marca, modelo, ano);
        veiculos.buscarPorPlaca(atualizado.placa())
                .filter(existente -> !existente.id().equals(veiculoId))
                .ifPresent(existente -> { throw new PlacaJaCadastradaException(); });
        if (!veiculos.atualizar(clienteId, atualizado)) {
            veiculos.buscarPorPlaca(atualizado.placa())
                    .filter(existente -> !existente.id().equals(veiculoId))
                    .ifPresent(existente -> { throw new PlacaJaCadastradaException(); });
            throw new VeiculoNaoEncontradoException();
        }
        return new DadosVeiculo(atualizado.id(), clienteId, atualizado.placa(), atualizado.marca(),
                atualizado.modelo(), atualizado.ano());
    }

    @Override
    @TransacaoDeEscrita
    public void excluir(UUID clienteId, UUID veiculoId) {
        Cliente cliente = clientes.buscarPorId(clienteId).orElseThrow(ClienteNaoEncontradoException::new);
        if (!cliente.possuiVeiculo(veiculoId)) throw new VeiculoNaoEncontradoException();
        Cliente.ExclusaoVeiculo exclusao = cliente.prepararExclusaoVeiculo(veiculoId);
        if (!veiculos.excluir(exclusao)) throw new VeiculoNaoEncontradoException();
    }
}
