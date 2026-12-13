package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import br.com.fiap.oficina.domain.Servico;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class RepositorioServicosPostgresql implements RepositorioServicos {
    private static final RowMapper<Servico> MAPEADOR = (rs, linha) -> Servico.restaurar(
            rs.getObject("id", UUID.class), rs.getString("descricao"), rs.getBigDecimal("preco"));

    private final JdbcTemplate jdbc;

    public RepositorioServicosPostgresql(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Servico> buscarPorId(UUID id) {
        return jdbc.query("SELECT id, descricao, preco FROM servico WHERE id = ?", MAPEADOR, id)
                .stream().findFirst();
    }

    @Override
    public List<Servico> listar() {
        return jdbc.query("SELECT id, descricao, preco FROM servico ORDER BY descricao, id", MAPEADOR);
    }

    @Override
    public boolean inserir(Servico servico) {
        try {
            return jdbc.update("INSERT INTO servico (id, descricao, preco) VALUES (?, ?, ?)",
                    servico.id(), servico.descricao(), servico.preco()) == 1;
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }

    @Override
    public boolean atualizar(Servico servico) {
        return jdbc.update("UPDATE servico SET descricao = ?, preco = ? WHERE id = ?",
                servico.descricao(), servico.preco(), servico.id()) == 1;
    }

    @Override
    public boolean excluir(UUID id) {
        return jdbc.update("DELETE FROM servico WHERE id = ?", id) == 1;
    }
}
