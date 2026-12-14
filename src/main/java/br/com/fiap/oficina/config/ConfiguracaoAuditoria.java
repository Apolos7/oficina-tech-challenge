package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.out.persistence.LeitorHistoricoEnvers;
import br.com.fiap.oficina.adapter.out.persistence.PoliticaAcessoHistoricoSpringSecurity;
import br.com.fiap.oficina.application.auditoria.ConsultaHistoricoAuditoria;
import br.com.fiap.oficina.application.auditoria.ConsultarHistoricoAuditoria;
import br.com.fiap.oficina.application.auditoria.LeitorHistoricoAuditoria;
import br.com.fiap.oficina.application.auditoria.PoliticaAcessoHistorico;
import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ConfiguracaoAuditoria {
    @Bean
    LeitorHistoricoAuditoria leitorHistoricoAuditoria(EntityManager entityManager) {
        return new LeitorHistoricoEnvers(entityManager);
    }

    @Bean
    PoliticaAcessoHistorico politicaAcessoHistorico() {
        return new PoliticaAcessoHistoricoSpringSecurity();
    }

    @Bean
    ConsultarHistoricoAuditoria consultarHistoricoAuditoria(LeitorHistoricoAuditoria leitor,
                                                             PoliticaAcessoHistorico politicaAcesso) {
        return new ConsultaHistoricoAuditoria(leitor, politicaAcesso);
    }
}
