package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.RepositorioContas;
import br.com.fiap.oficina.application.seguranca.DadosConta;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

public final class RepositorioContasJdbc implements RepositorioContas {
    private final JdbcTemplate jdbc;

    public RepositorioContasJdbc(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override public boolean existeUsuario(String nomeUsuario) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM conta WHERE lower(nome_usuario) = lower(?))",
                Boolean.class, nomeUsuario));
    }

    @Override public boolean existeAdministrador() {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM conta_papel "
                + "WHERE codigo_papel = 'ADMINISTRADOR')", Boolean.class));
    }

    @Override public boolean papeisExistem(Set<String> papeis) {
        Integer quantidade = jdbc.queryForObject("SELECT count(*) FROM papel_acesso WHERE codigo IN (" +
                String.join(",", papeis.stream().map(papel -> "?").toList()) + ")", Integer.class, papeis.toArray());
        return quantidade != null && quantidade == papeis.size();
    }

    @Override public void salvar(UUID id, String nomeUsuario, String hashSenha, Set<String> papeis) {
        jdbc.update("INSERT INTO conta (id, nome_usuario, hash_senha, ativa) VALUES (?, ?, ?, TRUE)",
                id, nomeUsuario, hashSenha);
        papeis.forEach(papel -> jdbc.update("INSERT INTO conta_papel (conta_id, codigo_papel) VALUES (?, ?)",
                id, papel));
    }

    @Override public void salvarParaCliente(UUID id, String nomeUsuario, String hashSenha, UUID clienteId,
                                             Set<String> papeis) {
        jdbc.update("INSERT INTO conta (id, nome_usuario, hash_senha, ativa, cliente_id) VALUES (?, ?, ?, TRUE, ?)",
                id, nomeUsuario, hashSenha, clienteId);
        papeis.forEach(papel -> jdbc.update("INSERT INTO conta_papel (conta_id, codigo_papel) VALUES (?, ?)",
                id, papel));
    }

    @Override public boolean senhaInicialPendente(String nomeUsuario) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT senha_inicial_pendente FROM conta "
                + "WHERE lower(nome_usuario) = lower(?)", Boolean.class, nomeUsuario));
    }

    @Override public Optional<String> hashSenha(String nomeUsuario) {
        return jdbc.query("SELECT hash_senha FROM conta WHERE lower(nome_usuario) = lower(?)",
                (rs, row) -> rs.getString("hash_senha"), nomeUsuario).stream().findFirst();
    }

    @Override public boolean atualizarSenha(String nomeUsuario, String hashAtual, String hashNovo) {
        return jdbc.update("UPDATE conta SET hash_senha = ?, senha_inicial_pendente = FALSE "
                        + "WHERE lower(nome_usuario) = lower(?) AND hash_senha = ?",
                hashNovo, nomeUsuario, hashAtual) == 1;
    }

    @Override public Optional<UUID> clienteIdVinculado(String nomeUsuario) {
        return jdbc.query("SELECT cliente_id FROM conta WHERE lower(nome_usuario) = lower(?) AND cliente_id IS NOT NULL",
                (rs, row) -> rs.getObject("cliente_id", UUID.class), nomeUsuario).stream().findFirst();
    }

    @Override public List<DadosConta> listar() {
        return jdbc.query("SELECT c.id, c.nome_usuario, c.ativa, cp.codigo_papel FROM conta c "
                        + "LEFT JOIN conta_papel cp ON cp.conta_id = c.id ORDER BY c.nome_usuario, cp.codigo_papel",
                (rs, row) -> new DadosConta(rs.getObject("id", UUID.class), rs.getString("nome_usuario"),
                        rs.getBoolean("ativa"), rs.getString("codigo_papel") == null ? List.of()
                                : List.of(rs.getString("codigo_papel"))))
                .stream().collect(java.util.stream.Collectors.groupingBy(DadosConta::id,
                        java.util.LinkedHashMap::new, java.util.stream.Collectors.toList()))
                .values().stream().map(linhas -> new DadosConta(linhas.getFirst().id(),
                        linhas.getFirst().nomeUsuario(), linhas.getFirst().ativa(),
                        linhas.stream().flatMap(linha -> linha.papeis().stream()).distinct().sorted().toList()))
                .toList();
    }
}
