package br.com.fiap.oficina;

import br.com.fiap.oficina.application.estoque.DadosItemEstoque;
import br.com.fiap.oficina.application.estoque.ItemEstoqueVinculadoException;
import br.com.fiap.oficina.application.port.in.GestaoEstoque;
import br.com.fiap.oficina.domain.ItemEstoque;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GestaoEstoqueIT {
    private static final String SCHEMA = "it_estoque_" + UUID.randomUUID().toString().replace("-", "");

    @Autowired
    private GestaoEstoque gestao;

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

    @AfterAll
    void removeEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS \"" + SCHEMA + "\" CASCADE");
    }

    @Test
    void cadastraConsultaListaAtualizaDescricaoERegistraEntrada() {
        DadosItemEstoque cadastrado = gestao.cadastrar("Filtro de óleo " + UUID.randomUUID(),
                ItemEstoque.Tipo.PECA, 4);

        assertEquals(4, cadastrado.quantidadeDisponivel());
        assertEquals(cadastrado, gestao.consultar(cadastrado.id()).orElseThrow());
        assertTrue(gestao.listar().stream().anyMatch(item -> item.id().equals(cadastrado.id())));

        DadosItemEstoque atualizado = gestao.atualizarDescricao(cadastrado.id(), "Filtro novo");
        assertEquals("Filtro novo", atualizado.descricao());
        assertEquals(4, atualizado.quantidadeDisponivel());

        DadosItemEstoque comEntrada = gestao.registrarEntrada(cadastrado.id(), 3);
        assertEquals(7, comEntrada.quantidadeDisponivel());
        assertEquals(7, gestao.consultar(cadastrado.id()).orElseThrow().quantidadeDisponivel());
    }

    @Test
    void recusaEntradaInvalidaEExclusaoComSaldoEPermiteExcluirItemSemSaldo() {
        DadosItemEstoque comSaldo = gestao.cadastrar("Óleo " + UUID.randomUUID(), ItemEstoque.Tipo.INSUMO, 2);

        assertThrows(IllegalArgumentException.class, () -> gestao.registrarEntrada(comSaldo.id(), 0));
        assertThrows(ItemEstoqueVinculadoException.class, () -> gestao.excluir(comSaldo.id()));
        assertEquals(2, gestao.consultar(comSaldo.id()).orElseThrow().quantidadeDisponivel());

        DadosItemEstoque semSaldo = gestao.cadastrar("Item descartável " + UUID.randomUUID(),
                ItemEstoque.Tipo.PECA, 0);
        gestao.excluir(semSaldo.id());
        assertTrue(gestao.consultar(semSaldo.id()).isEmpty());
    }

    @Test
    void impedeExcluirItemReferenciadoPorItemDeServicoMesmoCancelado() {
        DadosItemEstoque estoque = gestao.cadastrar("Peça vinculada " + UUID.randomUUID(),
                ItemEstoque.Tipo.PECA, 0);
        UUID clienteId = UUID.randomUUID();
        UUID veiculoId = UUID.randomUUID();
        UUID servicoId = UUID.randomUUID();
        UUID ordemId = UUID.randomUUID();
        UUID servicoOsId = UUID.randomUUID();
        UUID itemServicoId = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id, nome, documento, email) VALUES (?, ?, ?, ?)",
                clienteId, "Cliente", "52998224725", "cliente-" + clienteId + "@example.com");
        jdbc.update("INSERT INTO veiculo (id, cliente_id, placa, marca, modelo, ano) VALUES (?, ?, ?, ?, ?, ?)",
                veiculoId, clienteId, "ABC1234", "Marca", "Modelo", 2024);
        jdbc.update("INSERT INTO servico (id, descricao, preco) VALUES (?, ?, ?)",
                servicoId, "Serviço", 10);
        jdbc.update("INSERT INTO ordem_servico (id, cliente_id, veiculo_id, status, orcamento_enviado, "
                        + "decisao_inicial_registrada, rodada_adicional_em_avaliacao) VALUES (?, ?, ?, ?, ?, ?, ?)",
                ordemId, clienteId, veiculoId, "RECEBIDA", false, false, false);
        jdbc.update("INSERT INTO servico_os (id, ordem_servico_id, servico_id, descricao, preco_aplicado, adicional, "
                        + "situacao_orcamentaria, situacao_execucao) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                servicoOsId, ordemId, servicoId, "Serviço", 10, false, "PENDENTE", "NAO_INICIADO");
        jdbc.update("INSERT INTO item_do_servico (id, servico_os_id, item_estoque_id, quantidade, "
                        + "preco_unitario_aplicado, status) VALUES (?, ?, ?, ?, ?, ?)",
                itemServicoId, servicoOsId, estoque.id(), 1, 1, "CANCELADO");

        assertThrows(ItemEstoqueVinculadoException.class, () -> gestao.excluir(estoque.id()));
        assertTrue(gestao.consultar(estoque.id()).isPresent());
    }
}
