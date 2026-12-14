package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.in.GestaoClientes;
import br.com.fiap.oficina.application.port.in.GestaoServicos;
import br.com.fiap.oficina.application.port.in.GestaoVeiculos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class CoberturaAuditoriaRepositoriosIT {
    @Autowired GestaoClientes clientes;
    @Autowired GestaoVeiculos veiculos;
    @Autowired GestaoServicos servicos;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void limpar() {
        jdbc.update("DELETE FROM cliente_AUD");
        jdbc.update("DELETE FROM veiculo_AUD");
        jdbc.update("DELETE FROM servico_AUD");
        jdbc.update("DELETE FROM REVINFO");
        jdbc.update("DELETE FROM veiculo");
        jdbc.update("DELETE FROM cliente");
        jdbc.update("DELETE FROM servico");
    }

    @Test
    void auditaCadastrosDeClientesEVeiculosPelosFluxosDeAplicacao() {
        UUID clienteId = clientes.cadastrar("Ana", "52998224725", "ana@example.com", "71999999999").id();
        UUID veiculoId = veiculos.cadastrar(clienteId, "ABC1234", "Fiat", "Uno", 2020).id();

        assertEquals("Ana", jdbc.queryForObject("SELECT nome FROM cliente_AUD WHERE id = ?", String.class, clienteId));
        assertEquals("ABC1234", jdbc.queryForObject("SELECT placa FROM veiculo_AUD WHERE id = ?", String.class, veiculoId));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM REVINFO", Integer.class));
    }

    @Test
    void auditaInclusaoAlteracaoEExclusaoDeServicosPeloFluxoDeAplicacao() {
        var criado = servicos.cadastrar("Alinhamento", new BigDecimal("120.00"));
        servicos.atualizar(criado.id(), "Alinhamento 3D", new BigDecimal("180.50"));
        servicos.excluir(criado.id());

        var operacoes = jdbc.queryForList("SELECT REVTYPE FROM servico_AUD WHERE id = ? ORDER BY REV", Integer.class, criado.id());
        assertEquals(java.util.List.of(0, 1, 2), operacoes);
        assertEquals("Alinhamento", jdbc.queryForObject(
                "SELECT descricao FROM servico_AUD WHERE id = ? AND REVTYPE = 0", String.class, criado.id()));
        assertEquals("Alinhamento 3D", jdbc.queryForObject(
                "SELECT descricao FROM servico_AUD WHERE id = ? AND REVTYPE = 1", String.class, criado.id()));
    }
}
