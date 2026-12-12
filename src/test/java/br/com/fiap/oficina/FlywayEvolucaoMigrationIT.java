package br.com.fiap.oficina;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = "spring.flyway.enabled=false")
class FlywayEvolucaoMigrationIT {

    @Autowired
    private DataSource dataSource;

    @TempDir
    Path migracoes;

    private String schema;

    @BeforeEach
    void criaNomeDeEsquemaIsolado() {
        schema = "it_" + UUID.randomUUID().toString().replace("-", "");
    }

    @AfterEach
    void removeEsquemaTemporario() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("DROP SCHEMA IF EXISTS \"" + schema + "\" CASCADE");
        }
    }

    @Test
    void aplicaEmBancoVazioERegistraMigracaoForaDeOrdem() throws Exception {
        migration("V1__criar.sql", "CREATE TABLE eventos (valor integer NOT NULL);");
        migration("V3__registrar.sql", "INSERT INTO eventos VALUES (3);");
        Flyway flyway = flyway();

        assertEquals(2, flyway.migrate().migrationsExecuted);
        assertEquals(2, Arrays.stream(flyway.info().applied()).filter(info -> info.getVersion() != null).count());
        assertEquals(0, flyway.info().pending().length);
        assertTrue(flyway.validateWithResult().validationSuccessful);

        migration("V2__registrar.sql", "INSERT INTO eventos VALUES (2);");
        assertEquals(1, flyway.migrate().migrationsExecuted);
        assertTrue(Arrays.stream(flyway.info().all()).anyMatch(info -> info.getVersion() != null
                && info.getVersion().toString().equals("2") && info.getState() == MigrationState.OUT_OF_ORDER));
        assertEquals(0, flyway.info().pending().length);
        assertTrue(flyway.validateWithResult().validationSuccessful);
        assertEquals(List.of("1", "3", "2"), consultaLista("SELECT version FROM \"" + schema
                + "\".flyway_schema_history WHERE version IS NOT NULL AND success ORDER BY installed_rank"));
        assertEquals(List.of("2", "3"), consultaLista("SELECT valor FROM \"" + schema
                + "\".eventos ORDER BY valor"));
    }

    @Test
    void detectaChecksumAlteradoEImpedeMigracaoSeguinte() throws Exception {
        Path primeira = migration("V1__criar.sql", "CREATE TABLE eventos (valor integer);");
        Flyway flyway = flyway();
        assertEquals(1, flyway.migrate().migrationsExecuted);

        Files.writeString(primeira, "CREATE TABLE eventos (valor bigint);");
        migration("V2__registrar.sql", "INSERT INTO eventos VALUES (2);");
        assertFalse(flyway.validateWithResult().validationSuccessful);
        assertThrows(FlywayException.class, flyway::migrate);
        assertEquals("0", consultaTexto("SELECT count(*) FROM \"" + schema + "\".eventos"));
        assertEquals("1", consultaTexto("SELECT count(*) FROM \"" + schema
                + "\".flyway_schema_history WHERE version IS NOT NULL"));
    }

    @Test
    void falhaNaMigracaoInterrompeExecucaoDasSeguintes() throws Exception {
        migration("V1__falhar.sql", "CREATE TABLE nao_deve_existir (id integer);\nINSERT INTO tabela_inexistente VALUES (1);");
        migration("V2__posterior.sql", "CREATE TABLE nao_deve_executar (id integer);");
        Flyway flyway = flyway();

        assertThrows(FlywayException.class, flyway::migrate);
        assertEquals("1", consultaTexto("SELECT count(*) FROM information_schema.tables WHERE table_schema = '"
                + schema + "' AND table_name = 'nao_deve_existir'"));
        assertEquals("0", consultaTexto("SELECT count(*) FROM information_schema.tables WHERE table_schema = '"
                + schema + "' AND table_name = 'nao_deve_executar'"));
        assertEquals("0", consultaTexto("SELECT count(*) FROM \"" + schema
                + "\".flyway_schema_history WHERE version IS NOT NULL AND success"));
    }

    @Test
    void rejeitaMigracoesComMesmaVersaoSemAplicarNenhuma() throws Exception {
        migration("V1__primeira.sql", "CREATE TABLE primeira (id integer);");
        migration("V1__segunda.sql", "CREATE TABLE segunda (id integer);");

        assertThrows(FlywayException.class, () -> flyway().migrate());
        assertEquals("0", consultaTexto("SELECT count(*) FROM information_schema.tables WHERE table_schema = '"
                + schema + "' AND table_name IN ('primeira', 'segunda')"));
    }

    private Flyway flyway() {
        return Flyway.configure()
                .dataSource(dataSource)
                .schemas(schema)
                .defaultSchema(schema)
                .locations("filesystem:" + migracoes.toAbsolutePath())
                .outOfOrder(true)
                .load();
    }

    private Path migration(String nome, String sql) throws Exception {
        return Files.writeString(migracoes.resolve(nome), sql);
    }

    private String consultaTexto(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getString(1);
        }
    }

    private List<String> consultaLista(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            List<String> valores = new ArrayList<>();
            while (result.next()) {
                valores.add(result.getString(1));
            }
            return valores;
        }
    }
}
