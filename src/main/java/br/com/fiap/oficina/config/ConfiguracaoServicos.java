package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.out.persistence.RepositorioServicosPostgresql;
import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import br.com.fiap.oficina.application.servico.GerenciamentoServicos;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
class ConfiguracaoServicos {
    @Bean
    RepositorioServicos repositorioServicos(JdbcTemplate jdbc) {
        return new RepositorioServicosPostgresql(jdbc);
    }

    @Bean
    GerenciamentoServicos gerenciamentoServicos(RepositorioServicos repositorio) {
        return new GerenciamentoServicos(repositorio);
    }
}
