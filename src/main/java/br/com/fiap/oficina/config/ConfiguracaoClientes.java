package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.out.persistence.RepositorioClientesPostgresql;
import br.com.fiap.oficina.application.cliente.CadastroClientes;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
class ConfiguracaoClientes {
    @Bean
    RepositorioClientes repositorioClientes(JdbcTemplate jdbc) {
        return new RepositorioClientesPostgresql(jdbc);
    }

    @Bean
    CadastroClientes cadastroClientes(RepositorioClientes repositorio, GestaoContas contas) {
        return new CadastroClientes(repositorio, contas);
    }
}
