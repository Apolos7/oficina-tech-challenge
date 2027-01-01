package br.com.fiap.oficina.adapter.in.migration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

@Configuration
class ConfiguracaoMigracoes {
    @Bean
    Flyway flywayDaAplicacao(DataSource dataSource, Environment environment) {
        var configuracao = Flyway.configure().dataSource(dataSource)
                .locations(environment.getProperty("spring.flyway.locations", "classpath:db/migration"))
                .outOfOrder(environment.getProperty("spring.flyway.out-of-order", Boolean.class, true));
        String schemas = environment.getProperty("spring.flyway.schemas");
        if (schemas != null && !schemas.isBlank()) configuracao.schemas(schemas.split("\\s*,\\s*"));
        String schemaPadrao = environment.getProperty("spring.flyway.default-schema");
        if (schemaPadrao != null && !schemaPadrao.isBlank()) configuracao.defaultSchema(schemaPadrao);
        return configuracao.load();
    }

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    ApplicationRunner migrarNaInicializacao(CoordenadorMigracoes coordenador) {
        return args -> coordenador.migrarNaInicializacao();
    }
}

@Service
class CoordenadorMigracoes {
    private static final Logger logger = LoggerFactory.getLogger(CoordenadorMigracoes.class);
    private final Flyway flyway;
    private volatile boolean pronto;
    private volatile boolean validacaoBemSucedida;
    private volatile boolean falhaConhecida;
    private volatile Instant ultimaOperacao;

    CoordenadorMigracoes(Flyway flyway) { this.flyway = flyway; }

    synchronized void migrarNaInicializacao() {
        try {
            executarMigracoes();
        } catch (RuntimeException falha) {
            logger.error("Falha ao executar migrations na inicialização; tráfego de negócio bloqueado.", falha);
        }
    }

    synchronized ResultadoMigracao validar() {
        try {
            var resultado = flyway.validateWithResult();
            validacaoBemSucedida = resultado.validationSuccessful;
            pronto = validacaoBemSucedida && flyway.info().pending().length == 0;
            falhaConhecida = !validacaoBemSucedida;
            ultimaOperacao = Instant.now();
            return new ResultadoMigracao(validacaoBemSucedida, 0, List.of(),
                    validacaoBemSucedida ? "Histórico e arquivos válidos." : "Validação falhou; consulte os logs administrativos.");
        } catch (RuntimeException falha) {
            logger.error("Falha ao validar migrations; tráfego de negócio bloqueado.", falha);
            registrarFalha();
            return new ResultadoMigracao(false, 0, List.of(), "Validação falhou; consulte os logs administrativos.");
        }
    }

    synchronized ResultadoMigracao executarMigracoes() {
        try {
            List<String> pendentesAntes = Arrays.stream(flyway.info().pending())
                    .filter(info -> info.getVersion() != null)
                    .map(info -> info.getVersion().getVersion())
                    .toList();
            var resultado = flyway.migrate();
            var validacao = flyway.validateWithResult();
            validacaoBemSucedida = validacao.validationSuccessful;
            pronto = validacaoBemSucedida && flyway.info().pending().length == 0;
            falhaConhecida = !pronto;
            ultimaOperacao = Instant.now();
            List<String> executadas = resultado.migrationsExecuted == 0 ? List.of() : pendentesAntes;
            return new ResultadoMigracao(pronto, resultado.migrationsExecuted, executadas,
                    pronto ? "Migrações aplicadas e validadas." : "Migração ou validação incompleta; consulte o estado.");
        } catch (RuntimeException falha) {
            logger.error("Falha ao executar migrations administrativas; tráfego de negócio bloqueado.", falha);
            registrarFalha();
            return new ResultadoMigracao(false, 0, List.of(), "Execução falhou; consulte os logs administrativos.");
        }
    }

    EstadoMigracoes consultar() {
        try {
            List<EstadoMigracoes.MigrationItem> itens = Arrays.stream(flyway.info().all())
                    .map(this::mapear)
                    .toList();
            List<String> falhas = falhaConhecida
                    ? List.of("Uma execução ou validação anterior falhou; consulte os logs administrativos.")
                    : itens.stream().filter(item -> item.estado().contains("FAILED"))
                    .map(item -> "Falha registrada na migration " + item.versao() + ".").toList();
            return new EstadoMigracoes(pronto, validacaoBemSucedida, itens, falhas, ultimaOperacao);
        } catch (RuntimeException falha) {
            return new EstadoMigracoes(false, false, List.of(),
                    List.of("Histórico indisponível; consulte os logs administrativos."), ultimaOperacao);
        }
    }

    boolean pronto() { return pronto; }

    private EstadoMigracoes.MigrationItem mapear(MigrationInfo info) {
        String versao = info.getVersion() == null ? null : info.getVersion().getVersion();
        boolean aplicada = info.getInstalledRank() != null && info.getState().isApplied();
        return new EstadoMigracoes.MigrationItem(versao, info.getDescription(), info.getState().getDisplayName(),
                aplicada, info.getState().name().contains("OUT_OF_ORDER"));
    }

    private void registrarFalha() {
        pronto = false;
        validacaoBemSucedida = false;
        falhaConhecida = true;
        ultimaOperacao = Instant.now();
    }
}
