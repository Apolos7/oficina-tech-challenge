package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.application.ordemservico.FilaPriorizacao;
import java.util.List;
import java.util.UUID;

public interface RepositorioPriorizacao {
    FilaPriorizacao consultar();
    long bloquear();
    void substituir(List<UUID> ordens);
    void remover(UUID ordemId);
}
