package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.ordemservico.FilaPriorizacao;
import java.util.List;
import java.util.UUID;

public interface GestaoPriorizacao {
    FilaPriorizacao consultar();
    FilaPriorizacao substituir(long versao, List<UUID> ordens);
}
