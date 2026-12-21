package br.com.fiap.oficina.application.seguranca;

import java.util.List;
import java.util.UUID;

public record DadosConta(UUID id, String nomeUsuario, boolean ativa, List<String> papeis) {
    public DadosConta {
        papeis = List.copyOf(papeis);
    }
}
