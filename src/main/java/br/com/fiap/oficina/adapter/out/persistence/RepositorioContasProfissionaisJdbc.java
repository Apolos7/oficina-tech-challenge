package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.RepositorioContasProfissionais;
import br.com.fiap.oficina.application.seguranca.DadosContaProfissional;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

public final class RepositorioContasProfissionaisJdbc implements RepositorioContasProfissionais {
    private final JdbcTemplate jdbc;

    public RepositorioContasProfissionaisJdbc(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override public boolean existeUsuario(String nomeUsuario) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM professional_user WHERE lower(username) = lower(?))",
                Boolean.class, nomeUsuario));
    }

    @Override public boolean existeAdministrador() {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM professional_user_role "
                + "WHERE role_code = 'ADMINISTRADOR')", Boolean.class));
    }

    @Override public boolean papeisExistem(Set<String> papeis) {
        Integer quantidade = jdbc.queryForObject("SELECT count(*) FROM access_role WHERE code IN (" +
                String.join(",", papeis.stream().map(papel -> "?").toList()) + ")", Integer.class, papeis.toArray());
        return quantidade != null && quantidade == papeis.size();
    }

    @Override public void salvar(UUID id, String nomeUsuario, String hashSenha, Set<String> papeis) {
        jdbc.update("INSERT INTO professional_user (id, username, password_hash, active) VALUES (?, ?, ?, TRUE)",
                id, nomeUsuario, hashSenha);
        papeis.forEach(papel -> jdbc.update("INSERT INTO professional_user_role (user_id, role_code) VALUES (?, ?)",
                id, papel));
    }

    @Override public List<DadosContaProfissional> listar() {
        return jdbc.query("SELECT u.id, u.username, u.active, r.role_code FROM professional_user u "
                        + "LEFT JOIN professional_user_role r ON r.user_id = u.id ORDER BY u.username, r.role_code",
                (rs, row) -> new DadosContaProfissional(rs.getObject("id", UUID.class), rs.getString("username"),
                        rs.getBoolean("active"), rs.getString("role_code") == null ? List.of()
                                : List.of(rs.getString("role_code"))))
                .stream().collect(java.util.stream.Collectors.groupingBy(DadosContaProfissional::id,
                        java.util.LinkedHashMap::new, java.util.stream.Collectors.toList()))
                .values().stream().map(linhas -> new DadosContaProfissional(linhas.getFirst().id(),
                        linhas.getFirst().nomeUsuario(), linhas.getFirst().ativa(),
                        linhas.stream().flatMap(linha -> linha.papeis().stream()).distinct().sorted().toList()))
                .toList();
    }
}
