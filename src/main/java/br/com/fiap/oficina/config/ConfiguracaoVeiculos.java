package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.out.persistence.RepositorioVeiculosPostgresql;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.application.port.out.RepositorioVeiculos;
import br.com.fiap.oficina.application.veiculo.CadastroVeiculos;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
class ConfiguracaoVeiculos {
    @Bean
    RepositorioVeiculos repositorioVeiculos(EntityManager entityManager, PlatformTransactionManager transactionManager) {
        return new RepositorioVeiculosPostgresql(entityManager, transactionManager);
    }

    @Bean
    CadastroVeiculos cadastroVeiculos(RepositorioClientes clientes, RepositorioVeiculos veiculos) {
        return new CadastroVeiculos(clientes, veiculos);
    }
}
