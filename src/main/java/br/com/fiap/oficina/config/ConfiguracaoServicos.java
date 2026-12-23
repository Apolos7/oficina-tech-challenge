package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.out.persistence.RepositorioServicosPostgresql;
import br.com.fiap.oficina.adapter.out.persistence.LeituraTemposDeServicoJdbc;
import br.com.fiap.oficina.application.port.in.ConsultaTempoMedioServico;
import br.com.fiap.oficina.application.port.out.LeituraTemposDeServico;
import br.com.fiap.oficina.application.servico.ConsultaTempoMedioServicoHandler;
import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import br.com.fiap.oficina.application.servico.GerenciamentoServicos;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
class ConfiguracaoServicos {
    @Bean
    LeituraTemposDeServico leituraTemposDeServico(JdbcTemplate jdbc) { return new LeituraTemposDeServicoJdbc(jdbc); }

    @Bean
    ConsultaTempoMedioServico consultaTempoMedioServico(RepositorioServicos servicos, LeituraTemposDeServico tempos) {
        return new ConsultaTempoMedioServicoHandler(servicos, tempos);
    }
    @Bean
    RepositorioServicos repositorioServicos(JdbcTemplate jdbc) {
        return new RepositorioServicosPostgresql(jdbc);
    }

    @Bean
    GerenciamentoServicos gerenciamentoServicos(RepositorioServicos repositorio) {
        return new GerenciamentoServicos(repositorio);
    }
}
