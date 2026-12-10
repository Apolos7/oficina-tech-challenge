package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.application.cliente.DadosCliente;
import br.com.fiap.oficina.domain.Cliente;

import java.util.Optional;

public interface RepositorioClientes {
    Optional<DadosCliente> buscarPorDocumento(String documento);
    /** Insere apenas cliente sem veículos; clientes com veículos são recusados sem alteração. */
    boolean inserir(Cliente cliente);
}
