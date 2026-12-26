package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import(TempoMedioServicoIT.RelogioDeTeste.class)
class TempoMedioServicoIT {
    private static final String SCHEMA = "tempo_" + UUID.randomUUID().toString().replace("-", "");

    @TestConfiguration(proxyBeanMethods = false)
    static class RelogioDeTeste {
        @Bean
        @Primary
        Clock relogioDeTeste() {
            return Clock.fixed(Instant.parse("2026-12-25T00:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private GestaoOrdensDeServico ordens;
    @Autowired private WebApplicationContext context;
    @Autowired private PlatformTransactionManager transactionManager;

    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }

    @Test
    void calculaMediaPorServicoEPreservaDadosLegados() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID(), outro = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Ana", "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "ABC1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", outro, "Revisão", 20);
        String rota = "/api/servicos/" + servico + "/tempo-medio";
        mvc.perform(get(rota)).andExpect(status().isUnauthorized());
        mvc.perform(get(rota).with(jwt().authorities(new SimpleGrantedAuthority("ordem:executar"))))
                .andExpect(status().isForbidden());
        mvc.perform(get(rota).with(jwt().authorities(new SimpleGrantedAuthority("servico:consultar")))).andExpect(status().isOk()).andExpect(jsonPath("$.quantidadeExecucoes").value(0))
                .andExpect(jsonPath("$.mediaSegundos").isEmpty());
        mvc.perform(get("/api/servicos/" + UUID.randomUUID() + "/tempo-medio").with(jwt().authorities(new SimpleGrantedAuthority("servico:consultar")))).andExpect(status().isNotFound());

        UUID primeira = iniciarServico(cliente, veiculo, servico);
        UUID primeiroServico = idServico(primeira);
        OffsetDateTime inicioGravado = jdbc.queryForObject("SELECT iniciado_em FROM servico_os WHERE id = ?", OffsetDateTime.class, primeiroServico);
        assertNotNull(inicioGravado);
        ordens.concluirServico(primeira, primeiroServico);
        assertNotNull(jdbc.queryForObject("SELECT concluido_em FROM servico_os WHERE id = ?", OffsetDateTime.class, primeiroServico));
        OffsetDateTime inicio = OffsetDateTime.parse("2026-12-21T12:00:00Z");
        jdbc.update("UPDATE servico_os SET iniciado_em = ?, concluido_em = ? WHERE id = ?", inicio, inicio.plusSeconds(60), primeiroServico);

        UUID segunda = iniciarServico(cliente, veiculo, servico);
        UUID segundoServico = idServico(segunda);
        ordens.concluirServico(segunda, segundoServico);
        jdbc.update("UPDATE servico_os SET iniciado_em = ?, concluido_em = ? WHERE id = ?", inicio, inicio.plusSeconds(120), segundoServico);

        UUID legada = iniciarServico(cliente, veiculo, servico);
        UUID legadoServico = idServico(legada);
        jdbc.update("UPDATE servico_os SET iniciado_em = NULL WHERE id = ?", legadoServico);
        ordens.concluirServico(legada, legadoServico);
        assertNull(jdbc.queryForObject("SELECT iniciado_em FROM servico_os WHERE id = ?", OffsetDateTime.class, legadoServico));
        assertNotNull(jdbc.queryForObject("SELECT concluido_em FROM servico_os WHERE id = ?", OffsetDateTime.class, legadoServico));

        iniciarServico(cliente, veiculo, servico);
        UUID outraOrdem = iniciarServico(cliente, veiculo, outro);
        ordens.concluirServico(outraOrdem, idServico(outraOrdem));

        mvc.perform(get(rota).with(jwt().authorities(new SimpleGrantedAuthority("servico:consultar")))).andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.servicoId").value(servico.toString()))
                .andExpect(jsonPath("$.quantidadeExecucoes").value(2)).andExpect(jsonPath("$.mediaSegundos").value(90.0));
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/servicos/{id}/tempo-medio'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/servicos/{id}/tempo-medio'].get.responses['404']").exists());
    }

    @Test
    void rollbackReverteInicioEInstante() {
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Maria", "11144477735", "maria@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "DEF1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Freios", 10);
        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico));
        ordens.iniciarDiagnostico(ordem);
        ordens.enviarOrcamento(ordem);
        ordens.aprovarOrcamento(ordem);
        ordens.iniciarExecucao(ordem);
        UUID servicoOs = idServico(ordem);

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            ordens.iniciarExecucaoServico(ordem, servicoOs);
            status.setRollbackOnly();
        });
        assertEquals("NAO_INICIADO", jdbc.queryForObject("SELECT situacao_execucao FROM servico_os WHERE id = ?", String.class, servicoOs));
        assertNull(jdbc.queryForObject("SELECT iniciado_em FROM servico_os WHERE id = ?", OffsetDateTime.class, servicoOs));
    }

    private UUID iniciarServico(UUID cliente, UUID veiculo, UUID servico) {
        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico));
        ordens.iniciarDiagnostico(ordem);
        ordens.enviarOrcamento(ordem);
        ordens.aprovarOrcamento(ordem);
        ordens.iniciarExecucao(ordem);
        ordens.iniciarExecucaoServico(ordem, idServico(ordem));
        return ordem;
    }

    private UUID idServico(UUID ordem) {
        return jdbc.queryForObject("SELECT id FROM servico_os WHERE ordem_servico_id = ?", UUID.class, ordem);
    }
}
