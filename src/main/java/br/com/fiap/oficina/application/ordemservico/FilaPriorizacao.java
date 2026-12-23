package br.com.fiap.oficina.application.ordemservico;

import java.util.List;
import java.util.UUID;

public record FilaPriorizacao(long versao, List<UUID> ordens) {
    public FilaPriorizacao {
        ordens = List.copyOf(ordens);
    }
}
