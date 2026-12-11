package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoServicos;
import br.com.fiap.oficina.application.servico.DadosServico;
import br.com.fiap.oficina.application.servico.ServicoNaoEncontradoException;
import org.junit.jupiter.api.AfterAll;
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
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }

    @BeforeEach
    void limpaServicos() {
        jdbc.update("DELETE FROM servico");
    }

    @AfterAll
    void removeEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS \"" + SCHEMA + "\" CASCADE");
    }

    @Test
    void executaCrudPersistindoIdDescricaoEPreco() {
        DadosServico criado = gestao.cadastrar("Alinhamento", new BigDecimal("120.00"));

        assertEquals(criado, gestao.consultar(criado.id()).orElseThrow());
        assertEquals(1, gestao.listar().size());

        DadosServico atualizado = gestao.atualizar(criado.id(), "Alinhamento 3D", new BigDecimal("180.50"));

        assertEquals(criado.id(), atualizado.id());
        assertEquals("Alinhamento 3D", atualizado.descricao());
        assertEquals(new BigDecimal("180.50"), atualizado.preco());
        assertEquals(atualizado, gestao.consultar(criado.id()).orElseThrow());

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
        assertEquals(primeiro, gestao.consultar(primeiro.id()).orElseThrow());
        assertEquals(segundo, gestao.consultar(segundo.id()).orElseThrow());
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
