package br.com.fiap.oficina;

import br.com.fiap.oficina.application.estoque.ItemEstoqueNaoEncontradoException;
import br.com.fiap.oficina.application.estoque.ItemEstoqueVinculadoException;
import br.com.fiap.oficina.application.port.in.GestaoEstoque;
import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import br.com.fiap.oficina.application.port.in.GestaoPedidosDeCompra;
import br.com.fiap.oficina.domain.ItemEstoque;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class ExclusaoItemEstoqueIT {
    private static final String SCHEMA = "exclusao_estoque_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GestaoEstoque estoque;
    @Autowired private GestaoItensDaOrdemDeServico itens;
    @Autowired private GestaoOrdensDeServico ordens;
    @Autowired private GestaoPedidosDeCompra pedidos;
    private MockMvc mvc;
    private UUID ordem;
    private UUID servicoOs;

    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry properties) {
        String urlExterna = System.getenv("EXCLUSAO_ESTOQUE_TESTE_DATABASE_URL");
        if (urlExterna == null) {
            properties.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                    + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        } else {
            properties.add("spring.datasource.url", () -> urlExterna);
            properties.add("spring.datasource.username", () -> System.getenv("EXCLUSAO_ESTOQUE_TESTE_DATABASE_USERNAME"));
            properties.add("spring.datasource.password", () -> System.getenv("EXCLUSAO_ESTOQUE_TESTE_DATABASE_PASSWORD"));
        }
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        jdbc.update("DELETE FROM pedido_compra");
        jdbc.update("DELETE FROM pendencia_estoque");
        jdbc.update("DELETE FROM item_do_servico");
        jdbc.update("DELETE FROM priorizacao_os");
        jdbc.update("DELETE FROM servico_os");
        jdbc.update("DELETE FROM ordem_servico");
        jdbc.update("DELETE FROM item_estoque");
        jdbc.update("DELETE FROM veiculo");
        jdbc.update("DELETE FROM cliente");
        jdbc.update("DELETE FROM servico");
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id, nome, documento, email) VALUES (?, ?, ?, ?)", cliente, "Ana", "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO veiculo (id, cliente_id, placa, marca, modelo, ano) VALUES (?, ?, ?, ?, ?, ?)",
                veiculo, cliente, "ABC1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id, descricao, preco) VALUES (?, ?, ?)", servico, "Reparo", 10);
        ordem = ordens.receber(cliente, veiculo, List.of(servico));
        servicoOs = jdbc.queryForObject("SELECT id FROM servico_os WHERE ordem_servico_id = ?", UUID.class, ordem);
        ordens.iniciarDiagnostico(ordem);
    }

    @Test
    void excluiSomenteItemSemSaldoOuVinculos() throws Exception {
        UUID livre = cadastrar(0);
        UUID comSaldo = cadastrar(2);
        excluir(comSaldo).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ITEM_ESTOQUE_VINCULADO"));
        assertEquals(2, estoque.consultar(comSaldo).orElseThrow().quantidadeDisponivel());
        excluir(livre).andExpect(status().isNoContent());
        excluir(livre).andExpect(status().isNotFound());
    }

    @Test
    void pendenciaECancelamentoPreservamVinculoHistorico() throws Exception {
        UUID itemEstoque = cadastrar(0);
        UUID itemServico = itens.adicionar(ordem, servicoOs, itemEstoque, 1, BigDecimal.ONE).id();
        excluir(itemEstoque).andExpect(status().isConflict());
        assertEquals(1, contar("pendencia_estoque", itemEstoque));
        itens.cancelar(ordem, servicoOs, itemServico);
        assertEquals(0, contar("pendencia_estoque", itemEstoque));
        assertEquals("CANCELADO", statusDoItem(itemServico));
        excluir(itemEstoque).andExpect(status().isConflict());
        assertEquals(1, contar("item_do_servico", itemEstoque));
    }

    @Test
    void reservaEConsumoImpedemExclusaoMesmoComSaldoZero() throws Exception {
        UUID itemEstoque = cadastrar(1);
        UUID itemServico = itens.adicionar(ordem, servicoOs, itemEstoque, 1, BigDecimal.ONE).id();
        assertEquals("RESERVADO", statusDoItem(itemServico));
        excluir(itemEstoque).andExpect(status().isConflict());
        ordens.enviarOrcamento(ordem);
        ordens.aprovarOrcamento(ordem);
        ordens.iniciarExecucao(ordem);
        ordens.iniciarExecucaoServico(ordem, servicoOs);
        ordens.registrarConsumoItem(ordem, servicoOs, itemServico);
        assertEquals("UTILIZADO", statusDoItem(itemServico));
        excluir(itemEstoque).andExpect(status().isConflict());
        assertEquals(0, estoque.consultar(itemEstoque).orElseThrow().quantidadeDisponivel());
        assertEquals(1, contar("item_do_servico", itemEstoque));
    }

    @Test
    void pedidosAguardandoERecebidosImpedemExclusao() throws Exception {
        UUID itemEstoque = cadastrar(0);
        UUID itemServico = itens.adicionar(ordem, servicoOs, itemEstoque, 1, BigDecimal.ONE).id();
        ordens.enviarOrcamento(ordem);
        ordens.aprovarOrcamento(ordem);
        UUID pedido = pedidos.gerar(itemServico).id();
        excluir(itemEstoque).andExpect(status().isConflict());
        assertEquals("AGUARDANDO_RECEBIMENTO", statusDoPedido(pedido));
        pedidos.registrarRecebimento(pedido);
        assertEquals("RECEBIDO", statusDoPedido(pedido));
        assertEquals(0, contar("pendencia_estoque", itemEstoque));
        excluir(itemEstoque).andExpect(status().isConflict());
        assertEquals(1, contar("pedido_compra", itemEstoque));
        assertEquals(1, contar("item_do_servico", itemEstoque));
    }

    @Test
    void exclusaoConcorrenteComInclusaoNaOsNaoDeixaVinculoOrfao() throws Exception {
        UUID itemEstoque = cadastrar(0);
        CountDownLatch prontas = new CountDownLatch(2), inicio = new CountDownLatch(1);
        boolean incluiu;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var exclusao = executor.submit(() -> tentar(() -> estoque.excluir(itemEstoque), prontas, inicio));
            var inclusao = executor.submit(() -> tentar(() -> itens.adicionar(ordem, servicoOs, itemEstoque, 1, BigDecimal.ONE), prontas, inicio));
            assertTrue(prontas.await(15, TimeUnit.SECONDS));
            inicio.countDown();
            boolean excluiu = exclusao.get(30, TimeUnit.SECONDS);
            incluiu = inclusao.get(30, TimeUnit.SECONDS);
            assertNotEquals(excluiu, incluiu);
        }
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM item_do_servico i LEFT JOIN item_estoque e ON e.id = i.item_estoque_id WHERE e.id IS NULL", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM pendencia_estoque p LEFT JOIN item_estoque e ON e.id = p.item_estoque_id WHERE e.id IS NULL", Integer.class));
        assertEquals(contar("item_do_servico", itemEstoque), contar("pendencia_estoque", itemEstoque));
        assertEquals(incluiu ? 1 : 0, contar("item_do_servico", itemEstoque));
        assertEquals(incluiu, estoque.consultar(itemEstoque).isPresent());
    }

    @Test
    void exclusaoConcorrenteComEntradaNaoPerdeSaldo() throws Exception {
        UUID itemEstoque = cadastrar(0);
        CountDownLatch prontas = new CountDownLatch(2), inicio = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var exclusao = executor.submit(() -> tentar(() -> estoque.excluir(itemEstoque), prontas, inicio));
            var entrada = executor.submit(() -> tentar(() -> estoque.registrarEntrada(itemEstoque, 1), prontas, inicio));
            assertTrue(prontas.await(15, TimeUnit.SECONDS));
            inicio.countDown();
            boolean excluiu = exclusao.get(30, TimeUnit.SECONDS);
            boolean registrou = entrada.get(30, TimeUnit.SECONDS);
            assertNotEquals(excluiu, registrou);
            assertEquals(registrou ? 1 : 0, estoque.consultar(itemEstoque).map(item -> item.quantidadeDisponivel()).orElse(0));
        }
    }

    private UUID cadastrar(int quantidade) { return estoque.cadastrar("Filtro", ItemEstoque.Tipo.PECA, quantidade).id(); }

    private ResultActions excluir(UUID id) throws Exception {
        return mvc.perform(delete("/api/estoque/" + id).with(jwt().authorities(new SimpleGrantedAuthority("estoque:excluir"))));
    }

    private int contar(String tabela, UUID itemEstoque) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela + " WHERE item_estoque_id = ?", Integer.class, itemEstoque);
    }

    private String statusDoItem(UUID id) { return jdbc.queryForObject("SELECT status FROM item_do_servico WHERE id = ?", String.class, id); }
    private String statusDoPedido(UUID id) { return jdbc.queryForObject("SELECT status FROM pedido_compra WHERE id = ?", String.class, id); }

    private boolean tentar(Runnable operacao, CountDownLatch prontas, CountDownLatch inicio) throws InterruptedException {
        prontas.countDown();
        if (!inicio.await(15, TimeUnit.SECONDS)) throw new IllegalStateException("Tempo de espera esgotado");
        try {
            operacao.run();
            return true;
        } catch (ItemEstoqueVinculadoException | ItemEstoqueNaoEncontradoException | IllegalArgumentException erro) {
            return false;
        }
    }
}
