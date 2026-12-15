package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.out.persistence.RepositorioItensEstoquePostgresql;
import br.com.fiap.oficina.adapter.out.persistence.RepositorioOrdensDeServicoPostgresql;
import br.com.fiap.oficina.adapter.out.persistence.UnidadeDeTrabalhoSpring;
import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.port.out.UnidadeDeTrabalho;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
class ConfiguracaoOrdemDeServicoEEstoque {
    @Bean
    RepositorioOrdensDeServico repositorioOrdensDeServico(JdbcTemplate jdbc, EntityManager entityManager) {
        return new RepositorioOrdensDeServicoPostgresql(jdbc, entityManager);
    }

    @Bean
    RepositorioItensEstoque repositorioItensEstoque(JdbcTemplate jdbc, EntityManager entityManager) {
        return new RepositorioItensEstoquePostgresql(jdbc, entityManager);
    }

    @Bean
    UnidadeDeTrabalho unidadeDeTrabalho(PlatformTransactionManager transactionManager) {
        return new UnidadeDeTrabalhoSpring(new TransactionTemplate(transactionManager));
    }
}
