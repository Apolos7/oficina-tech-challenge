package br.com.fiap.oficina;

import br.com.fiap.oficina.application.ordemservico.FilaPriorizacao;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import br.com.fiap.oficina.application.port.in.GestaoPriorizacao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import java.util.List;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class PriorizacaoOsIT {
    private static final String SCHEMA = "fila_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GestaoOrdensDeServico ordens;
    @Autowired private GestaoPriorizacao fila;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private WebApplicationContext context;
    private UUID cliente, veiculo, servico;
    private MockMvc mvc;

    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())
                .defaultRequest(get("/").with(jwt().authorities(new SimpleGrantedAuthority("ordem:priorizar")))).build();
        jdbc.update("DELETE FROM priorizacao_os");
        jdbc.update("UPDATE fila_priorizacao_os SET versao = 0 WHERE id = 1");
        jdbc.update("DELETE FROM servico_os");
        jdbc.update("DELETE FROM ordem_servico");
        jdbc.update("DELETE FROM veiculo");
        jdbc.update("DELETE FROM cliente");
        jdbc.update("DELETE FROM servico");
        cliente = UUID.randomUUID(); veiculo = UUID.randomUUID(); servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Ana", "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "ABC1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
    }

    @Test
    void ordenaRemoveERejeitaAlteracoesInvalidasPelaApi() throws Exception {
        UUID primeira = aprovada(), segunda = aprovada(), semPrioridade = aprovada();
        UUID naoAprovada = ordens.receber(cliente, veiculo, List.of(servico));
        String rota = "/api/ordens-servico/priorizacao";
        mvc.perform(get(rota)).andExpect(status().isOk()).andExpect(jsonPath("$.versao").value(0))
                .andExpect(jsonPath("$.ordens").isEmpty()).andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(put(rota).contentType("application/json").content(corpo(0, segunda, primeira)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.versao").value(1))
                .andExpect(jsonPath("$.ordens[0]").value(segunda.toString()));
        mvc.perform(put(rota).contentType("application/json").content(corpo(0, primeira)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OPERACAO_INVALIDA"));
        mvc.perform(put(rota).contentType("application/json").content(corpo(1, primeira, primeira)))
                .andExpect(status().isBadRequest());
        mvc.perform(put(rota).contentType("application/json").content(corpo(1, UUID.randomUUID())))
                .andExpect(status().isBadRequest());
        mvc.perform(put(rota).contentType("application/json").content(corpo(1, naoAprovada)))
                .andExpect(status().isConflict());
        assertEquals(new FilaPriorizacao(1, List.of(segunda, primeira)), fila.consultar());
        mvc.perform(put(rota).contentType("application/json").content(corpo(1, primeira, segunda)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.versao").value(2));
        ordens.iniciarExecucao(semPrioridade);
        assertEquals(2, fila.consultar().versao());
        ordens.iniciarExecucao(primeira);
        assertEquals(new FilaPriorizacao(3, List.of(segunda)), fila.consultar());
        mvc.perform(put(rota).contentType("application/json").content(corpo(3)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.versao").value(4))
                .andExpect(jsonPath("$.ordens").isEmpty());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/ordens-servico/priorizacao'].put.responses['409']").exists());
    }

    @Test
    void exigeAutenticacaoEPermissaoDePriorizacao() throws Exception {
        MockMvc semCredencial = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String rota = "/api/ordens-servico/priorizacao";
        semCredencial.perform(get(rota)).andExpect(status().isUnauthorized());
        semCredencial.perform(put(rota).contentType("application/json").content(corpo(0))).andExpect(status().isUnauthorized());
        semCredencial.perform(get(rota).with(jwt().authorities(new SimpleGrantedAuthority("ordem:consultar"))))
                .andExpect(status().isForbidden());
        semCredencial.perform(put(rota).with(jwt().authorities(new SimpleGrantedAuthority("ordem:consultar")))
                .contentType("application/json").content(corpo(0))).andExpect(status().isForbidden());
        assertEquals(new FilaPriorizacao(0, List.of()), fila.consultar());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM papel_escopo WHERE codigo_papel = 'ATENDENTE' AND codigo_escopo = 'ordem:priorizar'", Integer.class));
    }

    @Test
    void atualizacoesConcorrentesNaoSobrescrevemUmaOutra() throws Exception {
        UUID primeira = aprovada(), segunda = aprovada();
        CountDownLatch prontas = new CountDownLatch(2), inicio = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var um = executor.submit(() -> tentarPriorizar(primeira, prontas, inicio));
            var dois = executor.submit(() -> tentarPriorizar(segunda, prontas, inicio));
            assertTrue(prontas.await(15, TimeUnit.SECONDS));
            inicio.countDown();
            assertEquals(1, List.of(um.get(30, TimeUnit.SECONDS), dois.get(30, TimeUnit.SECONDS)).stream().filter(Boolean::booleanValue).count());
            assertEquals(1, fila.consultar().ordens().size());
            assertEquals(1, fila.consultar().versao());
        }
    }

    @Test
    void inicioConcorrenteComPriorizacaoNuncaDeixaOrdemEmExecucaoNaFila() throws Exception {
        UUID ordem = aprovada();
        CountDownLatch prontas = new CountDownLatch(2), inicio = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var atualizar = executor.submit(() -> tentarPriorizar(ordem, prontas, inicio));
            var executar = executor.submit(() -> {
                prontas.countDown();
                if (!inicio.await(15, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
                ordens.iniciarExecucao(ordem);
                return null;
            });
            assertTrue(prontas.await(15, TimeUnit.SECONDS));
            inicio.countDown();
            atualizar.get(30, TimeUnit.SECONDS);
            executar.get(30, TimeUnit.SECONDS);
            assertTrue(fila.consultar().ordens().isEmpty());
            assertEquals("EM_EXECUCAO", jdbc.queryForObject("SELECT status FROM ordem_servico WHERE id = ?", String.class, ordem));
        }
    }

    @Test
    void rollbackRestauraFilaEVersao() {
        UUID ordem = aprovada();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            fila.substituir(0, List.of(ordem));
            status.setRollbackOnly();
        });
        assertEquals(new FilaPriorizacao(0, List.of()), fila.consultar());
    }

    private boolean tentarPriorizar(UUID ordem, CountDownLatch prontas, CountDownLatch inicio) throws InterruptedException {
        prontas.countDown();
        if (!inicio.await(15, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
        try { fila.substituir(0, List.of(ordem)); return true; }
        catch (IllegalStateException erro) { return false; }
    }

    private UUID aprovada() {
        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico));
        ordens.iniciarDiagnostico(ordem);
        ordens.enviarOrcamento(ordem);
        ordens.aprovarOrcamento(ordem);
        return ordem;
    }

    private String corpo(long versao, UUID... ids) {
        return "{\"versao\":" + versao + ",\"ordens\":["
                + String.join(",", Arrays.stream(ids).map(id -> "\"" + id + "\"").toList()) + "]}";
    }
}
