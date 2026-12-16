package br.com.fiap.oficina;

import br.com.fiap.oficina.application.cliente.DadosCliente;
import br.com.fiap.oficina.application.cliente.DocumentoJaCadastradoException;
import br.com.fiap.oficina.application.port.in.GestaoClientes;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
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

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CadastroClientesIT {
    private static final String SCHEMA = "it_" + UUID.randomUUID().toString().replace("-", "");

    @Autowired private GestaoClientes cadastro;
    @Autowired private RepositorioClientes repositorio;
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
    void limpaClientes() {
        jdbc.update("DELETE FROM cliente");
    }

    @AfterAll
    void removeEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS \"" + SCHEMA + "\" CASCADE");
    }

    @Test
    void persisteConsultaENaoSobrescreveDuplicado() {
        DadosCliente criado = cadastro.cadastrar("Ana", "529.982.247-25", "ana@example.com", "71999999999");
        assertEquals(criado, cadastro.consultar("52998224725").orElseThrow());
        assertThrows(DocumentoJaCadastradoException.class,
                () -> cadastro.cadastrar("Outra", "52998224725", "outra@example.com", null));
        assertEquals(criado, cadastro.consultar("529.982.247-25").orElseThrow());
        assertTrue(cadastro.consultar("04252011000110").isEmpty());
    }

    @Test
    void atualizaNomeEContatoSemAlterarDocumento() {
        DadosCliente criado = cadastro.cadastrar("Ana", "52998224725", "ana@example.com", null);

        DadosCliente atualizado = cadastro.atualizar(criado.id(), "Ana Martins", "ana.martins@example.com",
                "71999999999");

        assertEquals(criado.id(), atualizado.id());
        assertEquals("52998224725", atualizado.documento());
        assertEquals("Ana Martins", atualizado.nome());
        assertEquals("ana.martins@example.com", atualizado.email());
        assertEquals("71999999999", atualizado.telefone());
        assertEquals(atualizado, cadastro.consultar(criado.documento()).orElseThrow());
        assertThrows(IllegalArgumentException.class,
                () -> cadastro.atualizar(criado.id(), "", "ana@example.com", null));
        assertEquals(atualizado, cadastro.consultar(criado.documento()).orElseThrow());
    }

    @Test
    void recusaPersistirClienteComVeiculoSemCriarCadastro() {
        Cliente cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
        cliente.incluirVeiculo("ABC1234", "Fiat", "Uno", 2020);

        assertThrows(IllegalArgumentException.class, () -> repositorio.inserir(cliente));
        assertTrue(cliente.possuiVeiculos());
        assertTrue(cadastro.consultar("52998224725").isEmpty());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM cliente", Integer.class));
    }

    @Test
    void duplicidadeConcorrentePreservaUmUnicoCadastro() throws Exception {
        var pronto = new CountDownLatch(2);
        var inicio = new CountDownLatch(1);
        Callable<Boolean> tentativa = () -> {
            pronto.countDown();
            if (!inicio.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
            try {
                cadastro.cadastrar("Ana", "52998224725", "ana@example.com", null);
                return true;
            } catch (DocumentoJaCadastradoException e) {
                return false;
            }
        };
        try (var executor = Executors.newFixedThreadPool(2)) {
            var primeira = executor.submit(tentativa);
            var segunda = executor.submit(tentativa);
            assertTrue(pronto.await(10, TimeUnit.SECONDS));
            inicio.countDown();
            assertNotEquals(primeira.get(10, TimeUnit.SECONDS), segunda.get(10, TimeUnit.SECONDS));
        }
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM cliente", Integer.class));
    }

    @Test
    void restricaoDoBancoProtegeDuasInsercoesConcorrentes() throws Exception {
        var pronto = new CountDownLatch(2);
        var inicio = new CountDownLatch(1);
        Callable<Boolean> tentativa = () -> {
            var cliente = new Cliente("Ana", "52998224725", "ana@example.com", null);
            pronto.countDown();
            if (!inicio.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
            return repositorio.inserir(cliente);
        };
        try (var executor = Executors.newFixedThreadPool(2)) {
            var primeira = executor.submit(tentativa);
            var segunda = executor.submit(tentativa);
            assertTrue(pronto.await(10, TimeUnit.SECONDS));
            inicio.countDown();
            assertNotEquals(primeira.get(10, TimeUnit.SECONDS), segunda.get(10, TimeUnit.SECONDS));
        }
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM cliente", Integer.class));
    }
}
