package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.servico.TempoMedioServico;
import java.util.UUID;

public interface ConsultaTempoMedioServico {
    TempoMedioServico consultar(UUID servicoId);
}
