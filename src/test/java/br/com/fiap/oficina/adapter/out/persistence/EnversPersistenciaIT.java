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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.Executors;
import br.com.fiap.oficina.application.auditoria.IdentificadorUsuarioAutenticado;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class EnversPersistenciaIT {
    private record UsuarioTeste(String idUsuario) implements IdentificadorUsuarioAutenticado { }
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

    @Test
    void associaUsuarioAutenticadoARevisaoEDeixaSemAutorOperacaoSemContexto() {
        UUID comUsuario = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(new UsuarioTeste("usuario-123"), "", java.util.List.of()));
        try {
            transacao(() -> entityManager.persist(new ClienteJpa(comUsuario, "Ana", "52998224725", "ana@example.com", null)));
        } finally {
            SecurityContextHolder.clearContext();
        }

        UUID semUsuario = UUID.randomUUID();
        transacao(() -> entityManager.persist(new ClienteJpa(semUsuario, "Bia", "11144477735", "bia@example.com", null)));

        assertEquals("usuario-123", jdbc.queryForObject(
                "SELECT ACTOR_ID FROM REVINFO r JOIN cliente_AUD a ON a.REV = r.REV WHERE a.id = ?",
                String.class, comUsuario));
        assertNull(jdbc.queryForObject(
                "SELECT ACTOR_ID FROM REVINFO r JOIN cliente_AUD a ON a.REV = r.REV WHERE a.id = ?",
                String.class, semUsuario));
    }

    @Test
    void compartilhaRevisaoEAutorEntreAlteracoesDaMesmaTransacao() {
        UUID primeiro = UUID.randomUUID();
        UUID segundo = UUID.randomUUID();
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                new UsuarioTeste("usuario-transacao"), "", java.util.List.of()));
        SecurityContextHolder.setContext(contexto);
        try {
            transacao(() -> {
                entityManager.persist(new ClienteJpa(primeiro, "Ana", "52998224725", "ana@example.com", null));
                entityManager.persist(new ClienteJpa(segundo, "Bia", "11144477735", "bia@example.com", null));
            });
        } finally {
            SecurityContextHolder.clearContext();
        }

        var revisoes = jdbc.query("""
                SELECT a.id, a.REV, r.ACTOR_ID
                FROM cliente_AUD a JOIN REVINFO r ON r.REV = a.REV
                WHERE a.id IN (?, ?)
                """, (rs, row) -> new Object[]{rs.getObject("id", UUID.class), rs.getInt("REV"), rs.getString("ACTOR_ID")},
                primeiro, segundo);

        assertEquals(2, revisoes.size());
        assertEquals(revisoes.get(0)[1], revisoes.get(1)[1]);
        assertEquals("usuario-transacao", revisoes.get(0)[2]);
        assertEquals("usuario-transacao", revisoes.get(1)[2]);
    }

    @Test
    void isolaUsuariosEmTransacoesConcorrentes() throws Exception {
        UUID primeira = UUID.randomUUID();
        UUID segunda = UUID.randomUUID();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> gravarComo("usuario-a", primeira, "Ana"));
            var b = executor.submit(() -> gravarComo("usuario-b", segunda, "Bia"));
            a.get();
            b.get();
        }

        assertEquals("usuario-a", buscarAutor(primeira));
        assertEquals("usuario-b", buscarAutor(segunda));
    }

    private void transacao(Runnable operacao) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> operacao.run());
    }

    private void gravarComo(String usuario, UUID id, String nome) {
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(new UsuarioTeste(usuario), "", java.util.List.of()));
        SecurityContextHolder.setContext(contexto);
        try {
            transacao(() -> entityManager.persist(new ClienteJpa(id, nome,
                    usuario.equals("usuario-a") ? "52998224725" : "11144477735", usuario + "@example.com", null)));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private String buscarAutor(UUID id) {
        return jdbc.queryForObject(
                "SELECT ACTOR_ID FROM REVINFO r JOIN cliente_AUD a ON a.REV = r.REV WHERE a.id = ?",
                String.class, id);
    }
}
