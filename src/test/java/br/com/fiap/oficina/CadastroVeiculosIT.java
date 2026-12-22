package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoClientes;
import br.com.fiap.oficina.application.port.in.GestaoVeiculos;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.application.port.out.RepositorioVeiculos;
import br.com.fiap.oficina.application.veiculo.ClienteNaoEncontradoException;
import br.com.fiap.oficina.application.veiculo.PlacaJaCadastradaException;
import br.com.fiap.oficina.domain.Cliente;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CadastroVeiculosIT {
    private static final String SCHEMA = "it_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private GestaoClientes clientes;
    @Autowired private GestaoVeiculos veiculos;
    @Autowired private RepositorioClientes repositorioClientes;
    @Autowired private RepositorioVeiculos repositorioVeiculos;
    @Autowired private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }

    @BeforeEach
    void limpar() {
        jdbc.update("DELETE FROM veiculo");
        jdbc.update("DELETE FROM conta_papel");
        jdbc.update("DELETE FROM conta");
        jdbc.update("DELETE FROM cliente");
    }

    @AfterAll
    void removeEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS \"" + SCHEMA + "\" CASCADE");
    }

    @Test
    void cadastraConsultaEReconstituiAgregado() {
        UUID id = cadastrarCliente();
        var primeiro = veiculos.cadastrar(id, "ABC1234", "Fiat", "Uno", 2020);
        var segundo = veiculos.cadastrar(id, "DEF1A23", "Ford", "Ka", 2021);
        assertEquals(primeiro, veiculos.consultar("ABC1234").orElseThrow());
        assertTrue(veiculos.consultar("ZZZ9999").isEmpty());
        Cliente recuperado = repositorioClientes.buscarPorId(id).orElseThrow();
        assertEquals(id, recuperado.id());
        assertTrue(recuperado.possuiVeiculo(primeiro.id()));
        assertTrue(recuperado.possuiVeiculo(segundo.id()));
        assertThrows(PlacaJaCadastradaException.class,
                () -> veiculos.cadastrar(id, "ABC1234", "", "", 0));
        assertThrows(ClienteNaoEncontradoException.class,
                () -> veiculos.cadastrar(UUID.randomUUID(), "GHI1234", "Fiat", "Uno", 2020));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM veiculo", Integer.class));
    }

    @Test
    void atualizaVeiculoPelaRaizPreservandoIdentidadeEVinculo() {
        UUID clienteId = cadastrarCliente();
        var criado = veiculos.cadastrar(clienteId, "ABC1234", "Fiat", "Uno", 2020);
        veiculos.cadastrar(clienteId, "GHI1A23", "Chevrolet", "Onix", 2022);

        var atualizado = veiculos.atualizar(clienteId, criado.id(), "DEF1A23", "Ford", "Ka", 2021);

        assertEquals(criado.id(), atualizado.id());
        assertEquals(clienteId, atualizado.clienteId());
        assertEquals("DEF1A23", atualizado.placa());
        assertEquals("Ford", atualizado.marca());
        assertEquals("Ka", atualizado.modelo());
        assertEquals(2021, atualizado.ano());
        assertTrue(veiculos.consultar("ABC1234").isEmpty());
        assertEquals(atualizado, veiculos.consultar("DEF1A23").orElseThrow());
        assertThrows(IllegalArgumentException.class,
                () -> veiculos.atualizar(clienteId, UUID.randomUUID(), "GHI1A23", "Ford", "Ka", 2021));
        assertThrows(PlacaJaCadastradaException.class,
                () -> veiculos.atualizar(clienteId, criado.id(), "GHI1A23", "Fiat", "Uno", 2020));
        assertEquals("DEF1A23", veiculos.consultar("DEF1A23").orElseThrow().placa());
    }

    @Test
    void chaveEstrangeiraRecusaClienteRemovido() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        var inclusao = cliente.prepararInclusaoVeiculo("ABC1234", "Fiat", "Uno", 2020);
        assertThrows(ClienteNaoEncontradoException.class, () -> repositorioVeiculos.inserir(inclusao));
    }

    @Test
    void inclusaoIndividualNaoPersisteAlteracoesAdicionaisDoCliente() {
        UUID id = cadastrarCliente();
        Cliente cliente = repositorioClientes.buscarPorId(id).orElseThrow();
        cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 2020);
        var inclusao = cliente.prepararInclusaoVeiculo("DEF1234", "Ford", "Ka", 2021);
        assertTrue(repositorioVeiculos.inserir(inclusao));
        assertTrue(veiculos.consultar("ABC1234").isEmpty());
        assertEquals(id, veiculos.consultar("DEF1234").orElseThrow().clienteId());
    }

    @Test
    void restricaoDePlacaProtegeInsercoesConcorrentesNoRepositorio() throws Exception {
        UUID id = cadastrarCliente();
        Cliente primeiro = repositorioClientes.buscarPorId(id).orElseThrow();
        Cliente segundo = repositorioClientes.buscarPorId(id).orElseThrow();
        var a = primeiro.prepararInclusaoVeiculo("ABC1234", "Fiat", "Uno", 2020);
        var b = segundo.prepararInclusaoVeiculo("ABC1234", "Ford", "Ka", 2021);
        var pronto = new CountDownLatch(2);
        var inicio = new CountDownLatch(1);
        Callable<Boolean> tentativaA = () -> {
            pronto.countDown();
            if (!inicio.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
            return repositorioVeiculos.inserir(a);
        };
        Callable<Boolean> tentativaB = () -> {
            pronto.countDown();
            if (!inicio.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
            return repositorioVeiculos.inserir(b);
        };
        try (var executor = Executors.newFixedThreadPool(2)) {
            var resultadoA = executor.submit(tentativaA);
            var resultadoB = executor.submit(tentativaB);
            assertTrue(pronto.await(10, TimeUnit.SECONDS));
            inicio.countDown();
            boolean venceuA = resultadoA.get(10, TimeUnit.SECONDS);
            assertNotEquals(venceuA, resultadoB.get(10, TimeUnit.SECONDS));
            var salvo = veiculos.consultar("ABC1234").orElseThrow();
            assertEquals(venceuA ? a.veiculo().id() : b.veiculo().id(), salvo.id());
            assertEquals(venceuA ? "Fiat" : "Ford", salvo.marca());
        }
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM veiculo", Integer.class));
    }

    @Test
    void concorrenciaProtegePlacaEPreservaVeiculosDiferentes() throws Exception {
        UUID id = cadastrarCliente();
        assertEquals(1, executarConcorrentes(id, "ABC1234", "ABC1234"));
        assertEquals(2, executarConcorrentes(id, "DEF1234", "GHI1234"));
        Cliente cliente = repositorioClientes.buscarPorId(id).orElseThrow();
        assertEquals(3, cliente.veiculos().size());
    }

    private int executarConcorrentes(UUID clienteId, String primeira, String segunda) throws Exception {
        var pronto = new CountDownLatch(2);
        var inicio = new CountDownLatch(1);
        Function<String, Callable<Boolean>> tarefa = placa -> () -> {
            pronto.countDown();
            if (!inicio.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
            try {
                veiculos.cadastrar(clienteId, placa, "Fiat", "Uno", 2020);
                return true;
            } catch (PlacaJaCadastradaException e) {
                return false;
            }
        };
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(tarefa.apply(primeira));
            var b = executor.submit(tarefa.apply(segunda));
            assertTrue(pronto.await(10, TimeUnit.SECONDS));
            inicio.countDown();
            return (a.get(10, TimeUnit.SECONDS) ? 1 : 0) + (b.get(10, TimeUnit.SECONDS) ? 1 : 0);
        }
    }

    private UUID cadastrarCliente() {
        return clientes.cadastrar("Ana", "52998224725", "ana@example.com", null,
                "cliente-" + UUID.randomUUID(), "SenhaInicialSegura123").id();
    }
}
