package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.cliente.DadosCliente;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.domain.Cliente;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class RepositorioClientesPostgresql implements RepositorioClientes {
    private final EntityManager entityManager;
    private final TransactionTemplate transacaoIndependente;

    public RepositorioClientesPostgresql(EntityManager entityManager, PlatformTransactionManager transactionManager) {
        this.entityManager = entityManager;
        this.transacaoIndependente = new TransactionTemplate(transactionManager);
        this.transacaoIndependente.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DadosCliente> buscarPorDocumento(String documento) {
        return entityManager.createQuery("select c from ClienteJpa c where c.documento = :documento", ClienteJpa.class)
                .setParameter("documento", documento).getResultList().stream().findFirst()
                .map(RepositorioClientesPostgresql::dados);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Cliente> buscarPorId(UUID id) {
        return Optional.ofNullable(entityManager.find(ClienteJpa.class, id)).map(cliente -> {
            List<Cliente.DadosVeiculo> veiculos = entityManager
                    .createQuery("select v from VeiculoJpa v where v.clienteId = :clienteId order by v.id", VeiculoJpa.class)
                    .setParameter("clienteId", id).getResultList().stream()
                    .map(veiculo -> new Cliente.DadosVeiculo(veiculo.id, veiculo.placa, veiculo.marca,
                            veiculo.modelo, veiculo.ano)).toList();
            return Cliente.reconstituir(cliente.id, cliente.nome, cliente.documento, cliente.email,
                    cliente.telefone, veiculos);
        });
    }

    @Override
    public boolean inserir(Cliente cliente) {
        if (cliente.possuiVeiculos()) {
            throw new IllegalArgumentException("Cadastro de cliente com veículos ainda não é suportado");
        }
        try {
            return Boolean.TRUE.equals(transacaoIndependente.execute(status -> {
                entityManager.persist(new ClienteJpa(cliente.id(), cliente.nome(), cliente.documento(),
                        cliente.email(), cliente.telefone()));
                entityManager.flush();
                return true;
            }));
        } catch (RuntimeException exception) {
            if (violacaoDeRestricao(exception)) return false;
            throw exception;
        }
    }

    private static DadosCliente dados(ClienteJpa cliente) {
        return new DadosCliente(cliente.id, cliente.nome, cliente.documento, cliente.email, cliente.telefone);
    }

    private static boolean violacaoDeRestricao(Throwable erro) {
        while (erro != null) {
            if (erro instanceof ConstraintViolationException) return true;
            if (erro instanceof SQLException sql && ("23505".equals(sql.getSQLState()) || "23000".equals(sql.getSQLState()))) {
                return true;
            }
            erro = erro.getCause();
        }
        return false;
    }
}
