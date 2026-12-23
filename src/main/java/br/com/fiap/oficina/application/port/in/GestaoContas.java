package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.seguranca.DadosConta;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GestaoContas {
    DadosConta criar(String nomeUsuario, String senhaInicial, List<String> papeis);
    DadosConta criarParaCliente(String nomeUsuario, String senhaInicial, UUID clienteId);
    boolean senhaInicialPendente(String nomeUsuario);
    void alterarPropriaSenha(String nomeUsuario, String senhaNova);
    Optional<UUID> clienteIdVinculado(String nomeUsuario);
    List<DadosConta> listar();
}
