package br.com.fiap.oficina.adapter.out.security;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

public final class JdbcContaService implements UserDetailsService {
    private final JdbcTemplate jdbc;

    public JdbcContaService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public ContaAutenticada loadUserByUsername(String username) {
        var conta = jdbc.query("SELECT id, username, password_hash, active FROM security_account "
                        + "WHERE lower(username) = lower(?)",
                (rs, row) -> new DadosConta(rs.getObject("id", UUID.class), rs.getString("username"),
                        rs.getString("password_hash"), rs.getBoolean("active")), username)
                .stream().findFirst()
                .orElseThrow(() -> new UsernameNotFoundException("Credenciais inválidas"));
        List<String> roles = jdbc.query("SELECT role_code FROM security_account_role WHERE account_id = ? "
                        + "ORDER BY role_code", (rs, row) -> rs.getString("role_code"), conta.id());
        List<String> scopes = jdbc.query("SELECT DISTINCT rs.scope_code FROM security_account_role ur "
                        + "JOIN role_scope rs ON rs.role_code = ur.role_code WHERE ur.account_id = ? ORDER BY rs.scope_code",
                (rs, row) -> rs.getString("scope_code"), conta.id());
        return ContaAutenticada.criar(conta.username(), conta.passwordHash(), conta.active(), roles, scopes);
    }

    private record DadosConta(UUID id, String username, String passwordHash, boolean active) { }
}
