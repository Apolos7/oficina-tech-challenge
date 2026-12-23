package br.com.fiap.oficina.application.servico;

import br.com.fiap.oficina.application.TransacaoDeLeitura;
import br.com.fiap.oficina.application.port.in.ConsultaTempoMedioServico;
import br.com.fiap.oficina.application.port.out.LeituraTemposDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

public final class ConsultaTempoMedioServicoHandler implements ConsultaTempoMedioServico {
    private final RepositorioServicos servicos;
    private final LeituraTemposDeServico tempos;

    public ConsultaTempoMedioServicoHandler(RepositorioServicos servicos, LeituraTemposDeServico tempos) {
        this.servicos = servicos;
        this.tempos = tempos;
    }

    @Override
    @TransacaoDeLeitura
    public TempoMedioServico consultar(UUID servicoId) {
        servicos.buscarPorId(servicoId).orElseThrow(ServicoNaoEncontradoException::new);
        List<Duration> duracoes = tempos.buscarDuracoesConcluidas(servicoId);
        if (duracoes.isEmpty()) return new TempoMedioServico(servicoId, 0, null);
        BigDecimal total = duracoes.stream()
                .map(duracao -> BigDecimal.valueOf(duracao.getSeconds())
                        .add(BigDecimal.valueOf(duracao.getNano(), 9)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new TempoMedioServico(servicoId, duracoes.size(),
                total.divide(BigDecimal.valueOf(duracoes.size()), 3, RoundingMode.HALF_UP));
    }
}
