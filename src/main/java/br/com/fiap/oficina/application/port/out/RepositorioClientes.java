package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.application.cliente.DadosCliente;

import java.util.Optional;

public interface RepositorioClientes {
    Optional<DadosCliente> buscarPorDocumento(String documento);
    boolean inserir(DadosCliente cliente);
}
