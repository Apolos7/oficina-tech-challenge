package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.cliente.DadosCliente;
import java.util.Optional;
import java.util.UUID;

public interface GestaoClientes {
    DadosCliente cadastrar(String nome, String documento, String email, String telefone,
                           String nomeUsuario, String senhaInicial);
    Optional<DadosCliente> consultar(String documento);
    DadosCliente atualizar(UUID id, String nome, String email, String telefone);
    void excluir(UUID id);
}
