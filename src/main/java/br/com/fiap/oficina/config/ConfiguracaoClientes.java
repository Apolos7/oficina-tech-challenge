package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.out.persistence.RepositorioClientesPostgresql;
import br.com.fiap.oficina.application.cliente.CadastroClientes;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
class ConfiguracaoClientes {
    @Bean
    RepositorioClientes repositorioClientes(EntityManager entityManager, PlatformTransactionManager transactionManager) {
        return new RepositorioClientesPostgresql(entityManager, transactionManager);
    }

    @Bean
    CadastroClientes cadastroClientes(RepositorioClientes repositorio) {
        return new CadastroClientes(repositorio);
    }
}
