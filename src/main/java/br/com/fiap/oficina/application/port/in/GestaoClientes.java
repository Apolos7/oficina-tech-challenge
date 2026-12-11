package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.cliente.DadosCliente;
import java.util.Optional;

public interface GestaoClientes {
    DadosCliente cadastrar(String nome, String documento, String email, String telefone);
    Optional<DadosCliente> consultar(String documento);
}
