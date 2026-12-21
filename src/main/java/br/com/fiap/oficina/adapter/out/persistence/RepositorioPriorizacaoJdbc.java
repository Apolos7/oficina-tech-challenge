package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.ordemservico.FilaPriorizacao;
import br.com.fiap.oficina.application.port.out.RepositorioPriorizacao;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RepositorioPriorizacaoJdbc implements RepositorioPriorizacao {
    private final JdbcTemplate jdbc;

    public RepositorioPriorizacaoJdbc(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public FilaPriorizacao consultar() {
        return jdbc.query("SELECT f.versao, p.ordem_id FROM fila_priorizacao_os f "
                        + "LEFT JOIN priorizacao_os p ON f.id = 1 WHERE f.id = 1 ORDER BY p.posicao",
                rs -> {
                    List<UUID> ordens = new ArrayList<>();
                    long versao = 0;
                    while (rs.next()) {
                        versao = rs.getLong("versao");
                        UUID id = rs.getObject("ordem_id", UUID.class);
                        if (id != null) ordens.add(id);
                    }
                    return new FilaPriorizacao(versao, ordens);
                });
    }

    @Override
    public long bloquear() {
        return jdbc.queryForObject("SELECT versao FROM fila_priorizacao_os WHERE id = 1 FOR UPDATE", Long.class);
    }

    @Override
    public void substituir(List<UUID> ordens) {
        jdbc.update("DELETE FROM priorizacao_os");
        for (int i = 0; i < ordens.size(); i++) {
            jdbc.update("INSERT INTO priorizacao_os (ordem_id, posicao) VALUES (?, ?)", ordens.get(i), i + 1);
        }
        incrementarVersao();
    }

    @Override
    public void remover(UUID ordemId) {
        if (jdbc.update("DELETE FROM priorizacao_os WHERE ordem_id = ?", ordemId) > 0) incrementarVersao();
    }

    private void incrementarVersao() { jdbc.update("UPDATE fila_priorizacao_os SET versao = versao + 1 WHERE id = 1"); }
}
