package br.com.fiap.oficina;

import br.com.fiap.oficina.application.ordemservico.GestaoPedidosDeCompraCoordenacao;
import br.com.fiap.oficina.application.ordemservico.ReferenciaPedidoDeCompra;
import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.in.GestaoPedidosDeCompra;
import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.domain.ItemDoServico;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.PendenciaDeEstoque;
import br.com.fiap.oficina.domain.ValidacaoCpfCnpj;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ConcorrenciaEstoqueIT {
    private static final String SCHEMA = "it_" + UUID.randomUUID().toString().replace("-", "");

    @Autowired private RepositorioOrdensDeServico ordens;
    @Autowired private RepositorioItensEstoque estoques;
    @Autowired private GestaoItensDaOrdemDeServico gestaoItens;
    @Autowired private GestaoPedidosDeCompra gestaoPedidos;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JdbcTemplate jdbc;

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
    void disputaConcorrentePelaUltimaUnidadeReservaSomenteUmaOrdem() throws Exception {
        UUID itemEstoqueId = criarEstoque(1);
        OrdemDeServico primeira = criarOrdem(itemEstoqueId);
        OrdemDeServico segunda = criarOrdem(itemEstoqueId);
        CountDownLatch prontas = new CountDownLatch(2);
        CountDownLatch inicio = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var tentativaUm = executor.submit(() -> {
                prontas.countDown();
                if (!inicio.await(15, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
                return gestaoItens.adicionar(primeira.id(), primeira.servicos().getFirst().id(),
                        itemEstoqueId, 1, BigDecimal.ONE);
            });
            var tentativaDois = executor.submit(() -> {
                prontas.countDown();
                if (!inicio.await(15, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
                return gestaoItens.adicionar(segunda.id(), segunda.servicos().getFirst().id(),
                        itemEstoqueId, 1, BigDecimal.ONE);
            });
            assertTrue(prontas.await(15, TimeUnit.SECONDS));
            inicio.countDown();
            List<ItemDoServico.Status> status = List.of(tentativaUm.get(30, TimeUnit.SECONDS).status(),
                    tentativaDois.get(30, TimeUnit.SECONDS).status());
            assertEquals(1, status.stream().filter(value -> value == ItemDoServico.Status.RESERVADO).count());
            assertEquals(1, status.stream().filter(value -> value == ItemDoServico.Status.PENDENTE).count());
        }

        ItemEstoque estoque = estoques.buscarPorId(itemEstoqueId).orElseThrow();
        assertEquals(0, estoque.quantidadeDisponivel());
        assertEquals(1, estoque.pendencias().size());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM item_do_servico WHERE item_estoque_id = ? "
                + "AND status = 'RESERVADO'", Integer.class, itemEstoqueId));
    }

    @Test
    void geracaoConcorrenteDePedidoNaoDuplicaCompraDaMesmaPendencia() throws Exception {
        UUID itemEstoqueId = criarEstoque(0);
        OrdemDeServico ordem = criarOrdem(itemEstoqueId);
        var item = gestaoItens.adicionar(ordem.id(), ordem.servicos().getFirst().id(),
                itemEstoqueId, 2, BigDecimal.ONE);
        OrdemDeServico aguardando = ordens.buscarPorId(ordem.id()).orElseThrow();
        aguardando.gerarOrcamento();
        aguardando.aprovarOrcamento();
        executarEmTransacao(() -> ordens.salvar(aguardando));
        CountDownLatch prontas = new CountDownLatch(2);
        CountDownLatch inicio = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var primeira = executor.submit(() -> tentarGerarPedido(item.id(), prontas, inicio));
            var segunda = executor.submit(() -> tentarGerarPedido(item.id(), prontas, inicio));
            assertTrue(prontas.await(15, TimeUnit.SECONDS));
            inicio.countDown();
            assertEquals(1, List.of(primeira.get(30, TimeUnit.SECONDS), segunda.get(30, TimeUnit.SECONDS))
                    .stream().filter(Boolean::booleanValue).count());
        }

        ItemEstoque estoque = estoques.buscarPorId(itemEstoqueId).orElseThrow();
        assertEquals(1, estoque.pedidosDeCompra().size());
        assertEquals(List.of(new PendenciaDeEstoque(item.id(), 2)), estoque.pendencias());
    }

    @Test
    void recebimentoComFalhaNaPersistenciaNaoComitaSoAOrdemDeServico() {
        UUID itemEstoqueId = criarEstoque(0);
        OrdemDeServico ordem = criarOrdem(itemEstoqueId);
        var item = gestaoItens.adicionar(ordem.id(), ordem.servicos().getFirst().id(),
                itemEstoqueId, 2, BigDecimal.ONE);
        OrdemDeServico aguardando = ordens.buscarPorId(ordem.id()).orElseThrow();
        aguardando.gerarOrcamento();
        aguardando.aprovarOrcamento();
        executarEmTransacao(() -> ordens.salvar(aguardando));
        var pedido = gestaoPedidos.gerar(item.id());
        GestaoPedidosDeCompraCoordenacao comFalha = new GestaoPedidosDeCompraCoordenacao(ordens,
                new RepositorioItensEstoque() {
                    @Override public Optional<ItemEstoque> buscarPorId(UUID id) {
                        return estoques.buscarPorId(id);
                    }
                    @Override public Optional<ItemEstoque> buscarParaAtualizacao(UUID id) {
                        return estoques.buscarParaAtualizacao(id);
                    }
                    @Override public List<ItemEstoque> listar() { return estoques.listar(); }
                    @Override public Optional<ReferenciaPedidoDeCompra>
                    buscarReferenciaDoPedido(UUID pedidoId) {
                        return estoques.buscarReferenciaDoPedido(pedidoId);
                    }
                    @Override public void salvar(ItemEstoque estoque) {
                        throw new IllegalStateException("Falha simulada na persistência do recebimento");
                    }
                    @Override public boolean excluir(UUID id) { return estoques.excluir(id); }
                });

        assertThrows(IllegalStateException.class, () -> executarEmTransacao(
                () -> comFalha.registrarRecebimento(pedido.id())));
        assertEquals(ItemDoServico.Status.PENDENTE, ordens.buscarPorId(ordem.id()).orElseThrow()
                .servicos().getFirst().itens().getFirst().status());
        ItemEstoque estoque = estoques.buscarPorId(itemEstoqueId).orElseThrow();
        assertEquals(List.of(new PendenciaDeEstoque(item.id(), 2)), estoque.pendencias());
        assertEquals(0, estoque.quantidadeDisponivel());
        assertEquals(1, estoque.pedidosDeCompra().size());
    }

    private boolean tentarGerarPedido(UUID itemDoServicoId, CountDownLatch prontas, CountDownLatch inicio)
            throws InterruptedException {
        prontas.countDown();
        if (!inicio.await(15, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
        try {
            gestaoPedidos.gerar(itemDoServicoId);
            return true;
        } catch (IllegalStateException excecao) {
            return false;
        }
    }

    private UUID criarEstoque(int quantidade) {
        ItemEstoque estoque = new ItemEstoque("Peça de teste " + UUID.randomUUID(), ItemEstoque.Tipo.PECA);
        if (quantidade > 0) estoque.registrarEntrada(quantidade);
        executarEmTransacao(() -> estoques.salvar(estoque));
        return estoque.id();
    }

    private OrdemDeServico criarOrdem(UUID itemEstoqueId) {
        UUID clienteId = UUID.randomUUID();
        UUID veiculoId = UUID.randomUUID();
        UUID servicoCatalogoId = UUID.randomUUID();
        String documento = documentoValido();
        String placa = "ABC" + String.format("%04d", Math.floorMod(UUID.randomUUID().hashCode(), 10_000));
        String email = "cliente-" + clienteId + "@example.com";
        jdbc.update("INSERT INTO cliente (id, nome, documento, email) VALUES (?, ?, ?, ?)",
                clienteId, "Cliente de teste", documento, email);
        jdbc.update("INSERT INTO veiculo (id, cliente_id, placa, marca, modelo, ano) VALUES (?, ?, ?, ?, ?, ?)",
                veiculoId, clienteId, placa, "Marca", "Modelo", 2024);
        jdbc.update("INSERT INTO servico (id, descricao, preco) VALUES (?, ?, ?)",
                servicoCatalogoId, "Serviço de teste", BigDecimal.TEN);
        Cliente cliente = Cliente.reconstituir(clienteId, "Cliente de teste", documento, email, null,
                List.of(new Cliente.DadosVeiculo(veiculoId, placa, "Marca", "Modelo", 2024)));
        OrdemDeServico ordem = OrdemDeServico.receber(cliente, veiculoId);
        ordem.adicionarServico(servicoCatalogoId, "Serviço de teste", BigDecimal.TEN);
        ordem.iniciarDiagnostico();
        executarEmTransacao(() -> ordens.salvar(ordem));
        return ordem;
    }

    private void executarEmTransacao(Runnable operacao) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> operacao.run());
    }

    private String documentoValido() {
        int inicio = 100_000_000 + Math.floorMod(UUID.randomUUID().hashCode(), 900_000_000);
        for (int deslocamento = 0; deslocamento < 900_000_000; deslocamento++) {
            int candidato = 100_000_000 + (inicio - 100_000_000 + deslocamento) % 900_000_000;
            String documento = "00" + candidato;
            if (ValidacaoCpfCnpj.cpfValido(documento)) return documento;
        }
        throw new IllegalStateException("Não foi possível gerar CPF válido para o teste");
    }
}
