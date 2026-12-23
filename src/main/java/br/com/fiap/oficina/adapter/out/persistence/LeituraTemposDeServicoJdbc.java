package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.LeituraTemposDeServico;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class LeituraTemposDeServicoJdbc implements LeituraTemposDeServico {
    private final JdbcTemplate jdbc;

    public LeituraTemposDeServicoJdbc(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public List<Duration> buscarDuracoesConcluidas(UUID servicoId) {
        return jdbc.query("SELECT iniciado_em, concluido_em FROM servico_os WHERE servico_id = ? "
                        + "AND situacao_execucao = 'CONCLUIDO' AND iniciado_em IS NOT NULL AND concluido_em IS NOT NULL",
                (rs, linha) -> Duration.between(rs.getObject("iniciado_em", OffsetDateTime.class).toInstant(),
                        rs.getObject("concluido_em", OffsetDateTime.class).toInstant()), servicoId);
    }
}
