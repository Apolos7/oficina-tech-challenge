package br.com.fiap.oficina.application.seguranca;

import java.util.List;
import java.util.UUID;

public record DadosContaProfissional(UUID id, String nomeUsuario, boolean ativa, List<String> papeis) {
    public DadosContaProfissional {
        papeis = List.copyOf(papeis);
    }
}
