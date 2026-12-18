package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoServicos;
import br.com.fiap.oficina.application.servico.DadosServico;
import br.com.fiap.oficina.application.servico.ServicoNaoEncontradoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GestaoServicosIT {
    private static final String SCHEMA = "it_" + UUID.randomUUID().toString().replace("-", "");

    @Autowired
    private GestaoServicos gestao;

    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }

    @BeforeEach
    void limpaServicos() {
        jdbc.update("DELETE FROM servico");
    }

    @Test
    void executaCrudPersistindoIdDescricaoEPreco() {
        DadosServico criado = gestao.cadastrar("Alinhamento", new BigDecimal("120.00"));

        DadosServico consultado = gestao.consultar(criado.id()).orElseThrow();
        assertEquals(criado.id(), consultado.id());
        assertEquals(criado.descricao(), consultado.descricao());
        assertEquals(0, criado.preco().compareTo(consultado.preco()));
        assertEquals(1, gestao.listar().size());

        DadosServico atualizado = gestao.atualizar(criado.id(), "Alinhamento 3D", new BigDecimal("180.50"));

        assertEquals(criado.id(), atualizado.id());
        assertEquals("Alinhamento 3D", atualizado.descricao());
        assertEquals(new BigDecimal("180.50"), atualizado.preco());
        DadosServico consultadoAtualizado = gestao.consultar(criado.id()).orElseThrow();
        assertEquals(atualizado.id(), consultadoAtualizado.id());
        assertEquals(atualizado.descricao(), consultadoAtualizado.descricao());
        assertEquals(0, atualizado.preco().compareTo(consultadoAtualizado.preco()));

        gestao.excluir(criado.id());

        assertTrue(gestao.consultar(criado.id()).isEmpty());
        assertTrue(gestao.listar().isEmpty());
        assertThrows(ServicoNaoEncontradoException.class, () -> gestao.excluir(criado.id()));
    }

    @Test
    void aceitaDescricoesRepetidasEIdentificaCadaServicoPorUuid() {
        DadosServico primeiro = gestao.cadastrar("Troca de óleo", new BigDecimal("100.00"));
        DadosServico segundo = gestao.cadastrar("Troca de óleo", new BigDecimal("150.00"));

        assertNotEquals(primeiro.id(), segundo.id());
        assertEquals(2, gestao.listar().size());
        DadosServico primeiroConsultado = gestao.consultar(primeiro.id()).orElseThrow();
        assertEquals(primeiro.id(), primeiroConsultado.id());
        assertEquals(primeiro.descricao(), primeiroConsultado.descricao());
        assertEquals(0, primeiro.preco().compareTo(primeiroConsultado.preco()));
        DadosServico segundoConsultado = gestao.consultar(segundo.id()).orElseThrow();
        assertEquals(segundo.id(), segundoConsultado.id());
        assertEquals(segundo.descricao(), segundoConsultado.descricao());
        assertEquals(0, segundo.preco().compareTo(segundoConsultado.preco()));
    }

    @Test
    void bancoImpedeDescricaoVaziaEPrecoNegativo() {
        UUID id = UUID.randomUUID();

        assertThrows(DataIntegrityViolationException.class, () ->
                jdbc.update("INSERT INTO servico (id, descricao, preco) VALUES (?, ?, ?)",
                        id, " ", BigDecimal.ONE));
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbc.update("INSERT INTO servico (id, descricao, preco) VALUES (?, ?, ?)",
                        UUID.randomUUID(), "Alinhamento", BigDecimal.valueOf(-1)));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM servico", Integer.class));
    }
}
