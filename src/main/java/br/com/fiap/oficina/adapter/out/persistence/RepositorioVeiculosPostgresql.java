package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.RepositorioVeiculos;
import br.com.fiap.oficina.application.veiculo.ClienteNaoEncontradoException;
import br.com.fiap.oficina.application.veiculo.DadosVeiculo;
import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.domain.Veiculo;
import jakarta.persistence.EntityManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.util.Optional;

public class RepositorioVeiculosPostgresql implements RepositorioVeiculos {
    private final EntityManager entityManager;
    private final TransactionTemplate transacaoIndependente;

    public RepositorioVeiculosPostgresql(EntityManager entityManager, PlatformTransactionManager transactionManager) {
        this.entityManager = entityManager;
        this.transacaoIndependente = new TransactionTemplate(transactionManager);
        this.transacaoIndependente.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DadosVeiculo> buscarPorPlaca(String placa) {
        return entityManager.createQuery("select v from VeiculoJpa v where v.placa = :placa", VeiculoJpa.class)
                .setParameter("placa", placa).getResultList().stream().findFirst()
                .map(v -> new DadosVeiculo(v.id, v.clienteId, v.placa, v.marca, v.modelo, v.ano));
    }

    @Override
    public boolean inserir(Cliente.InclusaoVeiculo inclusao) {
        Veiculo veiculo = inclusao.veiculo();
        try {
            return Boolean.TRUE.equals(transacaoIndependente.execute(status -> {
                if (entityManager.find(ClienteJpa.class, inclusao.clienteId()) == null) {
                    throw new ClienteNaoEncontradoException();
                }
                entityManager.persist(new VeiculoJpa(veiculo.id(), inclusao.clienteId(), veiculo.placa(),
                        veiculo.marca(), veiculo.modelo(), veiculo.ano()));
                entityManager.flush();
                return true;
            }));
        } catch (RuntimeException exception) {
            String estadoSql = estadoSql(exception);
            if ("23503".equals(estadoSql) || "23506".equals(estadoSql)) throw new ClienteNaoEncontradoException();
            if ("23505".equals(estadoSql) || "23000".equals(estadoSql)) return false;
            throw exception;
        }
    }

    private static String estadoSql(Throwable erro) {
        while (erro != null) {
            if (erro instanceof SQLException sql && sql.getSQLState() != null) return sql.getSQLState();
            erro = erro.getCause();
        }
        return null;
    }
}
