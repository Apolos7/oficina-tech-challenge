package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.RepositorioVeiculos;
import br.com.fiap.oficina.application.veiculo.ClienteNaoEncontradoException;
import br.com.fiap.oficina.application.veiculo.DadosVeiculo;
import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.domain.Veiculo;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

public final class RepositorioVeiculosPostgresql implements RepositorioVeiculos {
    private final JdbcTemplate jdbc;

    public RepositorioVeiculosPostgresql(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<DadosVeiculo> buscarPorPlaca(String placa) {
        return jdbc.query("SELECT id, cliente_id, placa, marca, modelo, ano FROM veiculo WHERE placa = ?",
                (rs, numero) -> new DadosVeiculo(rs.getObject("id", UUID.class),
                        rs.getObject("cliente_id", UUID.class), rs.getString("placa"), rs.getString("marca"),
                        rs.getString("modelo"), rs.getInt("ano")), placa).stream().findFirst();
    }

    public boolean inserir(Cliente.InclusaoVeiculo inclusao) {
        Veiculo veiculo = inclusao.veiculo();
        try {
            return jdbc.update("INSERT INTO veiculo (id, cliente_id, placa, marca, modelo, ano) VALUES (?, ?, ?, ?, ?, ?)",
                    veiculo.id(), inclusao.clienteId(), veiculo.placa(),
                    veiculo.marca(), veiculo.modelo(), veiculo.ano()) == 1;
        } catch (DuplicateKeyException exception) {
            return false;
        } catch (DataIntegrityViolationException exception) {
            if (exception.getMostSpecificCause() instanceof SQLException sql
                    && ("23503".equals(sql.getSQLState()) || "23506".equals(sql.getSQLState()))) {
                throw new ClienteNaoEncontradoException();
            }
            throw exception;
        }
    }

    @Override
    public boolean atualizar(UUID clienteId, Veiculo veiculo) {
        try {
            return jdbc.update("UPDATE veiculo SET placa = ?, marca = ?, modelo = ?, ano = ? "
                            + "WHERE id = ? AND cliente_id = ?", veiculo.placa(), veiculo.marca(), veiculo.modelo(),
                    veiculo.ano(), veiculo.id(), clienteId) == 1;
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }

    @Override
    public boolean excluir(Cliente.ExclusaoVeiculo exclusao) {
        try {
            return jdbc.update("DELETE FROM veiculo WHERE id = ? AND cliente_id = ?",
                    exclusao.veiculoId(), exclusao.clienteId()) == 1;
        } catch (DataIntegrityViolationException erro) {
            throw RestricaoDeVinculo.traduzir(erro);
        }
    }
}
