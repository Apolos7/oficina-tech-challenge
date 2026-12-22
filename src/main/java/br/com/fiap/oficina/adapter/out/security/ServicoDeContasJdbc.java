package br.com.fiap.oficina.adapter.out.security;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

public final class ServicoDeContasJdbc implements UserDetailsService {
    private final JdbcTemplate jdbc;

    public ServicoDeContasJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public ContaAutenticada loadUserByUsername(String nomeUsuario) {
        var conta = jdbc.query("SELECT id, nome_usuario, hash_senha, ativa, senha_inicial_pendente FROM conta "
                        + "WHERE lower(nome_usuario) = lower(?)",
                (rs, row) -> new DadosDeAutenticacao(rs.getObject("id", UUID.class), rs.getString("nome_usuario"),
                        rs.getString("hash_senha"), rs.getBoolean("ativa"), rs.getBoolean("senha_inicial_pendente")), nomeUsuario)
                .stream().findFirst()
                .orElseThrow(() -> new UsernameNotFoundException("Credenciais inválidas"));
        List<String> papeis = jdbc.query("SELECT codigo_papel FROM conta_papel WHERE conta_id = ? "
                        + "ORDER BY codigo_papel", (rs, row) -> rs.getString("codigo_papel"), conta.id());
        List<String> escopos = jdbc.query("SELECT DISTINCT pe.codigo_escopo FROM conta_papel cp "
                        + "JOIN papel_escopo pe ON pe.codigo_papel = cp.codigo_papel "
                        + "WHERE cp.conta_id = ? ORDER BY pe.codigo_escopo",
                (rs, row) -> rs.getString("codigo_escopo"), conta.id());
        return ContaAutenticada.criar(conta.nomeUsuario(), conta.hashSenha(), conta.ativa(),
                conta.senhaInicialPendente(), papeis, escopos);
    }

    private record DadosDeAutenticacao(UUID id, String nomeUsuario, String hashSenha, boolean ativa,
                                       boolean senhaInicialPendente) { }
}
