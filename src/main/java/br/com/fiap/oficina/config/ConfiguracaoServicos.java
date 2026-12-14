package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.out.persistence.RepositorioServicosPostgresql;
import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import br.com.fiap.oficina.application.servico.GerenciamentoServicos;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
class ConfiguracaoServicos {
    @Bean
    RepositorioServicos repositorioServicos(EntityManager entityManager, PlatformTransactionManager transactionManager) {
        return new RepositorioServicosPostgresql(entityManager, transactionManager);
    }

    @Bean
    GerenciamentoServicos gerenciamentoServicos(RepositorioServicos repositorio) {
        return new GerenciamentoServicos(repositorio);
    }
}
