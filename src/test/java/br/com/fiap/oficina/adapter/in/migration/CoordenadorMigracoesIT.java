package br.com.fiap.oficina.adapter.in.migration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoordenadorMigracoesIT {
    @TempDir
    Path migrations;

    private String schema;

    @BeforeEach
    void criaEsquemaIsolado() {
        schema = "mig_" + UUID.randomUUID().toString().replace("-", "");
    }

    @Test
    void executaPendentesELiberaProntidaoSomenteDepoisDaValidacao() throws Exception {
        migration("V1__criar_tabela.sql", "CREATE TABLE registro (id integer);");
        CoordenadorMigracoes coordenador = coordenador();

        assertFalse(coordenador.pronto());
        assertEquals(1, coordenador.consultar().migrations().stream().filter(item -> !item.aplicada()).count());
        var resultado = coordenador.executarMigracoes();

        assertTrue(resultado.sucesso());
        assertEquals(1, resultado.migrationsExecutadas());
        assertEquals("1", resultado.versoesExecutadas().getFirst());
        assertTrue(coordenador.pronto());
    }

    @Test
    void informaExecucaoForaDeOrdem() throws Exception {
        migration("V1__criar_tabela.sql", "CREATE TABLE registro (id integer);");
        migration("V3__registro_tres.sql", "INSERT INTO registro VALUES (3);");
        CoordenadorMigracoes coordenador = coordenador();
        assertTrue(coordenador.executarMigracoes().sucesso());

        migration("V2__registro_dois.sql", "INSERT INTO registro VALUES (2);");
        assertEquals("Pending", coordenador.consultar().migrations().stream()
                .filter(item -> "2".equals(item.versao())).findFirst().orElseThrow().estado());
        assertTrue(coordenador.executarMigracoes().sucesso());
        assertTrue(coordenador.consultar().migrations().stream()
                .filter(item -> "2".equals(item.versao())).findFirst().orElseThrow().foraDeOrdem());
    }

    @Test
    void checksumDivergenteMantemTrafegoBloqueado() throws Exception {
        Path script = migration("V1__criar_tabela.sql", "CREATE TABLE registro (id integer);");
        CoordenadorMigracoes coordenador = coordenador();
        assertTrue(coordenador.executarMigracoes().sucesso());
        Files.writeString(script, "CREATE TABLE registro (id bigint);");

        assertFalse(coordenador.validar().sucesso());
        assertFalse(coordenador.pronto());
    }

    @Test
    void falhaDeExecucaoNaoInformaSucessoENaoLiberaTrafego() throws Exception {
        migration("V1__falhar.sql", "INSERT INTO tabela_ausente VALUES (1);");
        CoordenadorMigracoes coordenador = coordenador();

        var resultado = coordenador.executarMigracoes();
        assertFalse(resultado.sucesso());
        assertFalse(coordenador.pronto());
        assertFalse(coordenador.consultar().falhasConhecidas().isEmpty());
    }

    @Test
    void bloqueiaRotasDeNegocioAteQueAsMigrationsSejamValidadas() throws Exception {
        migration("V1__criar_tabela.sql", "CREATE TABLE registro (id integer);");
        CoordenadorMigracoes coordenador = coordenador();
        var bloqueio = new BloqueioDeTráfegoDeNegocio(coordenador);
        var request = new MockHttpServletRequest("GET", "/api/clientes");
        var response = new MockHttpServletResponse();

        assertFalse(bloqueio.preHandle(request, response, new Object()));
        assertEquals(503, response.getStatus());
        assertTrue(response.getContentAsString().contains("migrations ainda não foram validadas"));
        assertTrue(coordenador.executarMigracoes().sucesso());
        assertTrue(bloqueio.preHandle(request, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void solicitaçõesConcorrentesNaoExecutamAMesmaMigrationDuasVezes() throws Exception {
        migration("V1__criar_tabela.sql", "CREATE TABLE registro (id integer);");
        CoordenadorMigracoes coordenador = coordenador();
        CountDownLatch inicio = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var uma = executor.submit(() -> { inicio.await(); return coordenador.executarMigracoes(); });
            var duas = executor.submit(() -> { inicio.await(); return coordenador.executarMigracoes(); });
            inicio.countDown();
            assertTrue(uma.get().sucesso());
            assertTrue(duas.get().sucesso());
            assertEquals(1, uma.get().migrationsExecutadas() + duas.get().migrationsExecutadas());
        }
    }

    private CoordenadorMigracoes coordenador() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:" + schema + ";DB_CLOSE_DELAY=-1", "sa", "");
        Flyway flyway = Flyway.configure().dataSource(dataSource).schemas(schema).defaultSchema(schema)
                .locations("filesystem:" + migrations.toAbsolutePath()).outOfOrder(true).load();
        return new CoordenadorMigracoes(flyway);
    }

    private Path migration(String name, String sql) throws Exception {
        return Files.writeString(migrations.resolve(name), sql);
    }
}
