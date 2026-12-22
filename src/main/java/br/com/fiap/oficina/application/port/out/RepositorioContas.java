package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.application.seguranca.DadosConta;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface RepositorioContas {
    boolean existeUsuario(String nomeUsuario);
    boolean existeAdministrador();
    boolean papeisExistem(Set<String> papeis);
    void salvar(UUID id, String nomeUsuario, String hashSenha, Set<String> papeis);
    void salvarParaCliente(UUID id, String nomeUsuario, String hashSenha, UUID clienteId, Set<String> papeis);
    List<DadosConta> listar();
}
