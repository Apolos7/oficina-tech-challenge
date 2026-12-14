package br.com.fiap.oficina.adapter.out.persistence;

import jakarta.persistence.EntityManager;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class EnversPersistenciaIT {
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;

    @BeforeEach
    void limpar() {
        jdbc.update("DELETE FROM cliente_AUD");
        jdbc.update("DELETE FROM REVINFO");
        jdbc.update("DELETE FROM cliente");
    }

    @Test
    void registraInclusaoAlteracaoExclusaoEPermiteRecuperarRevisoes() {
        UUID id = UUID.randomUUID();
        transacao(() -> entityManager.persist(new ClienteJpa(id, "Ana", "52998224725", "ana@example.com", null)));
        transacao(() -> {
            ClienteJpa cliente = entityManager.find(ClienteJpa.class, id);
            cliente.nome = "Ana Silva";
        });
        transacao(() -> entityManager.remove(entityManager.find(ClienteJpa.class, id)));

        TransactionTemplate transacao = new TransactionTemplate(transactionManager);
        transacao.executeWithoutResult(status -> {
            AuditReader reader = AuditReaderFactory.get(entityManager);
            var revisoes = reader.getRevisions(ClienteJpa.class, id);
            assertEquals(3, revisoes.size());
            assertEquals("Ana", reader.find(ClienteJpa.class, id, revisoes.get(0)).nome);
            assertEquals("Ana Silva", reader.find(ClienteJpa.class, id, revisoes.get(1)).nome);
            assertNull(reader.find(ClienteJpa.class, id, revisoes.get(2)));

            var operacoes = reader.createQuery().forRevisionsOfEntity(ClienteJpa.class, false, true)
                    .add(org.hibernate.envers.query.AuditEntity.id().eq(id)).getResultList();
            assertEquals(RevisionType.ADD, ((Object[]) operacoes.get(0))[2]);
            assertEquals(RevisionType.MOD, ((Object[]) operacoes.get(1))[2]);
            assertEquals(RevisionType.DEL, ((Object[]) operacoes.get(2))[2]);
        });
    }

    @Test
    void rollbackNaoPersisteNemDadosNemRevisao() {
        UUID id = UUID.randomUUID();
        transacao(() -> entityManager.persist(new ClienteJpa(id, "Ana", "52998224725", "ana@example.com", null)));
        int revisoesAntes = jdbc.queryForObject("SELECT count(*) FROM REVINFO", Integer.class);

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            entityManager.find(ClienteJpa.class, id).nome = "Alteração revertida";
            entityManager.flush();
            status.setRollbackOnly();
        });

        assertEquals("Ana", jdbc.queryForObject("SELECT nome FROM cliente WHERE id = ?", String.class, id));
        assertEquals(revisoesAntes, jdbc.queryForObject("SELECT count(*) FROM REVINFO", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM cliente_AUD WHERE id = ?", Integer.class, id));
    }

    private void transacao(Runnable operacao) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> operacao.run());
    }
}
