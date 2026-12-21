package br.com.fiap.oficina;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class MigrationTempoServicoIT {
    @Test
    void preservaServicoEmExecucaoDeEsquemaAnterior() {
        String banco = "jdbc:h2:mem:migracao_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        DriverManagerDataSource dataSource = new DriverManagerDataSource(banco, "sa", "");
        Flyway.configure().dataSource(dataSource).target("2026.12.14.00.00.00").outOfOrder(true).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), catalogo = UUID.randomUUID();
        UUID ordem = UUID.randomUUID(), servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Ana", "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "ABC1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", catalogo, "Reparo", 10);
        jdbc.update("INSERT INTO ordem_servico (id,cliente_id,veiculo_id,status,orcamento_enviado,decisao_inicial_registrada,rodada_adicional_em_avaliacao) VALUES (?,?,?,?,?,?,?)",
                ordem, cliente, veiculo, "EM_EXECUCAO", true, true, false);
        jdbc.update("INSERT INTO servico_os (id,ordem_servico_id,servico_id,descricao,preco_aplicado,adicional,situacao_orcamentaria,situacao_execucao) VALUES (?,?,?,?,?,?,?,?)",
                servico, ordem, catalogo, "Reparo", 10, false, "APROVADO", "EM_EXECUCAO");

        Flyway flyway = Flyway.configure().dataSource(dataSource).outOfOrder(true).load();
        flyway.migrate();
        assertTrue(flyway.validateWithResult().validationSuccessful);
        assertEquals("EM_EXECUCAO", jdbc.queryForObject("SELECT situacao_execucao FROM servico_os WHERE id = ?", String.class, servico));
        assertNull(jdbc.queryForObject("SELECT iniciado_em FROM servico_os WHERE id = ?", Object.class, servico));
        assertNull(jdbc.queryForObject("SELECT concluido_em FROM servico_os WHERE id = ?", Object.class, servico));
    }
}
