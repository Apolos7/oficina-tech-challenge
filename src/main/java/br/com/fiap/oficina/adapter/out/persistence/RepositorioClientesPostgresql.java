package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.cliente.DadosCliente;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.domain.Cliente;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

public final class RepositorioClientesPostgresql implements RepositorioClientes {
    private final JdbcTemplate jdbc;

    public RepositorioClientesPostgresql(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<DadosCliente> buscarPorDocumento(String documento) {
        return jdbc.query("SELECT id, nome, documento, email, telefone FROM cliente WHERE documento = ?",
                (rs, numero) -> new DadosCliente(rs.getObject("id", UUID.class), rs.getString("nome"),
                        rs.getString("documento"), rs.getString("email"), rs.getString("telefone")), documento)
                .stream().findFirst();
    }

    @Override
    public Optional<Cliente> buscarPorId(UUID id) {
        return jdbc.query("SELECT id, nome, documento, email, telefone FROM cliente WHERE id = ? FOR UPDATE",
                (rs, numero) -> new DadosCliente(rs.getObject("id", UUID.class), rs.getString("nome"),
                        rs.getString("documento"), rs.getString("email"), rs.getString("telefone")), id)
                .stream().findFirst().map(dados -> {
                    List<Cliente.DadosVeiculo> veiculos = jdbc.query(
                            "SELECT id, placa, marca, modelo, ano FROM veiculo WHERE cliente_id = ?",
                            (rs, numero) -> new Cliente.DadosVeiculo(rs.getObject("id", UUID.class),
                                    rs.getString("placa"), rs.getString("marca"), rs.getString("modelo"),
                                    rs.getInt("ano")), id);
                    return Cliente.reconstituir(dados.id(), dados.nome(), dados.documento(), dados.email(),
                            dados.telefone(), veiculos);
                });
    }

    @Override
    public boolean inserir(Cliente cliente) {
        if (cliente.possuiVeiculos()) {
            throw new IllegalArgumentException("Cadastro de cliente com veículos ainda não é suportado");
        }
        try {
            return jdbc.update("INSERT INTO cliente (id, nome, documento, email, telefone) VALUES (?, ?, ?, ?, ?)",
                    cliente.id(), cliente.nome(), cliente.documento(), cliente.email(), cliente.telefone()) == 1;
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }

    @Override
    public boolean atualizar(Cliente cliente) {
        return jdbc.update("UPDATE cliente SET nome = ?, email = ?, telefone = ? WHERE id = ?",
                cliente.nome(), cliente.email(), cliente.telefone(), cliente.id()) == 1;
    }

    @Override
    public boolean excluir(UUID id) {
        try {
            return jdbc.update("DELETE FROM cliente WHERE id = ?", id) == 1;
        } catch (DataIntegrityViolationException erro) {
            throw RestricaoDeVinculo.traduzir(erro);
        }
    }
}
