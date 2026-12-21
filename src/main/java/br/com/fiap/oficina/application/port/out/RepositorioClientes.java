package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.application.cliente.DadosCliente;
import br.com.fiap.oficina.domain.Cliente;

import java.util.Optional;
import java.util.UUID;

public interface RepositorioClientes {
    Optional<DadosCliente> buscarPorDocumento(String documento);
    boolean inserir(Cliente cliente);
    Optional<Cliente> buscarPorId(UUID id);
    boolean atualizar(Cliente cliente);
    boolean excluir(UUID id);
}
