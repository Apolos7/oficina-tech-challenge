package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.out.persistence.RepositorioVeiculosPostgresql;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.application.port.out.RepositorioVeiculos;
import br.com.fiap.oficina.application.veiculo.CadastroVeiculos;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
class ConfiguracaoVeiculos {
    @Bean
    RepositorioVeiculos repositorioVeiculos(JdbcTemplate jdbc) {
        return new RepositorioVeiculosPostgresql(jdbc);
    }

    @Bean
    CadastroVeiculos cadastroVeiculos(RepositorioClientes clientes, RepositorioVeiculos veiculos) {
        return new CadastroVeiculos(clientes, veiculos);
    }
}
