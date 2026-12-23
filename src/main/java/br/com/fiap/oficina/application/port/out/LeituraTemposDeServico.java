package br.com.fiap.oficina.application.port.out;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

public interface LeituraTemposDeServico {
    List<Duration> buscarDuracoesConcluidas(UUID servicoId);
}
