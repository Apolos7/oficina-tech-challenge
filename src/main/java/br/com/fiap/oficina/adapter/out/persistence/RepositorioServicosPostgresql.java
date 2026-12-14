package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import br.com.fiap.oficina.domain.Servico;
import jakarta.persistence.EntityManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class RepositorioServicosPostgresql implements RepositorioServicos {
    private final EntityManager entityManager;
    private final TransactionTemplate transacaoIndependente;

    public RepositorioServicosPostgresql(EntityManager entityManager, PlatformTransactionManager transactionManager) {
        this.entityManager = entityManager;
        this.transacaoIndependente = new TransactionTemplate(transactionManager);
        this.transacaoIndependente.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Servico> buscarPorId(UUID id) {
        return Optional.ofNullable(entityManager.find(ServicoJpa.class, id)).map(RepositorioServicosPostgresql::dominio);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Servico> listar() {
        return entityManager.createQuery("select s from ServicoJpa s order by s.descricao, s.id", ServicoJpa.class)
                .getResultList().stream().map(RepositorioServicosPostgresql::dominio).toList();
    }

    @Override
    public boolean inserir(Servico servico) {
        try {
            return Boolean.TRUE.equals(transacaoIndependente.execute(status -> {
                entityManager.persist(new ServicoJpa(servico.id(), servico.descricao(), servico.preco()));
                entityManager.flush();
                return true;
            }));
        } catch (RuntimeException exception) {
            if (violacaoDeChave(exception)) return false;
            throw exception;
        }
    }

    @Override
    @Transactional
    public boolean atualizar(Servico servico) {
        ServicoJpa persistido = entityManager.find(ServicoJpa.class, servico.id());
        if (persistido == null) return false;
        persistido.descricao = servico.descricao();
        persistido.preco = servico.preco();
        return true;
    }

    @Override
    @Transactional
    public boolean excluir(UUID id) {
        ServicoJpa persistido = entityManager.find(ServicoJpa.class, id);
        if (persistido == null) return false;
        entityManager.remove(persistido);
        return true;
    }

    private static Servico dominio(ServicoJpa servico) {
        return Servico.restaurar(servico.id, servico.descricao, servico.preco);
    }

    private static boolean violacaoDeChave(Throwable erro) {
        while (erro != null) {
            if (erro instanceof org.hibernate.exception.ConstraintViolationException) return true;
            if (erro instanceof SQLException sql && ("23505".equals(sql.getSQLState()) || "23000".equals(sql.getSQLState()))) {
                return true;
            }
            erro = erro.getCause();
        }
        return false;
    }
}
