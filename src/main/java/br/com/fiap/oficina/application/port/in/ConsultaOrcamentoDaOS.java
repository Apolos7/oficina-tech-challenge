package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.ordemservico.DadosOrcamentoDaOS;

import java.util.Optional;
import java.util.UUID;

public interface ConsultaOrcamentoDaOS {
    Optional<DadosOrcamentoDaOS> consultar(UUID ordemId);
}
