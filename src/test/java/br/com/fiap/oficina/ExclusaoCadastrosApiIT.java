package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoClientes;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import br.com.fiap.oficina.application.port.in.GestaoVeiculos;
import br.com.fiap.oficina.application.cliente.CadastroVinculadoException;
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
import org.springframework.web.context.WebApplicationContext;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class ExclusaoCadastrosApiIT {
    private static final String SCHEMA = "exclusao_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private JdbcTemplate jdbc;
    @Autowired private WebApplicationContext context;
    @Autowired private GestaoClientes clientes;
    @Autowired private GestaoVeiculos veiculos;
    @Autowired private GestaoOrdensDeServico ordens;
    private MockMvc mvc;

    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry properties) {
        String urlExterna = System.getenv("EXCLUSAO_TESTE_DATABASE_URL");
        if (urlExterna == null) {
            properties.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                    + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        } else {
            properties.add("spring.datasource.url", () -> urlExterna);
            properties.add("spring.datasource.username", () -> System.getenv("EXCLUSAO_TESTE_DATABASE_USERNAME"));
            properties.add("spring.datasource.password", () -> System.getenv("EXCLUSAO_TESTE_DATABASE_PASSWORD"));
        }
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        jdbc.update("DELETE FROM servico_os");
        jdbc.update("DELETE FROM ordem_servico");
        jdbc.update("DELETE FROM veiculo");
        jdbc.update("DELETE FROM conta_papel");
        jdbc.update("DELETE FROM conta");
        jdbc.update("DELETE FROM cliente");
        jdbc.update("DELETE FROM servico");
    }

    @Test
    void excluiSomenteCadastrosSemVinculosEProtegeOperacoes() throws Exception {
        UUID cliente = cadastrarLegado("Ana", "52998224725", "ana@example.com");
        UUID veiculo = veiculos.cadastrar(cliente, "ABC1234", "Fiat", "Uno", 2020).id();
        String clienteUrl = "/api/clientes/" + cliente;
        String veiculoUrl = clienteUrl + "/veiculos/" + veiculo;

        mvc.perform(delete(clienteUrl)).andExpect(status().isUnauthorized());
        mvc.perform(delete(veiculoUrl)).andExpect(status().isUnauthorized());
        mvc.perform(delete(clienteUrl).with(jwt().authorities(new SimpleGrantedAuthority("cliente:consultar"))))
                .andExpect(status().isForbidden());
        mvc.perform(delete(veiculoUrl).with(jwt().authorities(new SimpleGrantedAuthority("veiculo:consultar"))))
                .andExpect(status().isForbidden());
        mvc.perform(delete(clienteUrl).with(jwt().authorities(new SimpleGrantedAuthority("cliente:excluir"))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CADASTRO_VINCULADO"));
        mvc.perform(delete("/api/clientes/" + UUID.randomUUID() + "/veiculos/" + veiculo)
                        .with(jwt().authorities(new SimpleGrantedAuthority("veiculo:excluir"))))
                .andExpect(status().isNotFound());
        UUID outroCliente = cadastrarLegado("Maria", "11144477735", "maria@example.com");
        mvc.perform(delete("/api/clientes/" + outroCliente + "/veiculos/" + veiculo)
                        .with(jwt().authorities(new SimpleGrantedAuthority("veiculo:excluir"))))
                .andExpect(status().isNotFound());

        mvc.perform(delete(veiculoUrl).with(jwt().authorities(new SimpleGrantedAuthority("veiculo:excluir"))))
                .andExpect(status().isNoContent()).andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(delete(veiculoUrl).with(jwt().authorities(new SimpleGrantedAuthority("veiculo:excluir"))))
                .andExpect(status().isNotFound());
        mvc.perform(delete(clienteUrl).with(jwt().authorities(new SimpleGrantedAuthority("cliente:excluir"))))
                .andExpect(status().isNoContent());
        mvc.perform(delete(clienteUrl).with(jwt().authorities(new SimpleGrantedAuthority("cliente:excluir"))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/clientes/{id}'].delete.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/clientes/{clienteId}/veiculos/{veiculoId}'].delete.responses['204']").exists());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM papel_escopo WHERE codigo_papel = 'ATENDENTE' AND codigo_escopo IN ('cliente:excluir','veiculo:excluir')", Integer.class));
    }

    @Test
    void ordemVinculadaImpedeExclusaoSemAlterarDados() throws Exception {
        UUID cliente = cadastrarLegado("Ana", "52998224725", "ana@example.com");
        UUID veiculo = veiculos.cadastrar(cliente, "ABC1234", "Fiat", "Uno", 2020).id();
        UUID outroVeiculo = veiculos.cadastrar(cliente, "DEF1234", "Fiat", "Argo", 2021).id();
        UUID servico = UUID.randomUUID();
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Revisão", 10);
        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico));
        mvc.perform(delete("/api/clientes/" + cliente + "/veiculos/" + veiculo)
                        .with(jwt().authorities(new SimpleGrantedAuthority("veiculo:excluir"))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CADASTRO_VINCULADO"));
        mvc.perform(delete("/api/clientes/" + cliente).with(jwt().authorities(new SimpleGrantedAuthority("cliente:excluir"))))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/clientes/" + cliente + "/veiculos/" + outroVeiculo)
                        .with(jwt().authorities(new SimpleGrantedAuthority("veiculo:excluir"))))
                .andExpect(status().isNoContent());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM veiculo WHERE id = ?", Integer.class, veiculo));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM ordem_servico WHERE id = ?", Integer.class, ordem));
    }

    @Test
    void concorrenciaEntreExcluirClienteECadastrarVeiculoPreservaIntegridade() throws Exception {
        UUID cliente = cadastrarLegado("Ana", "52998224725", "ana@example.com");
        CountDownLatch prontas = new CountDownLatch(2), inicio = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var exclusao = executor.submit(() -> tentar(() -> clientes.excluir(cliente), prontas, inicio));
            var cadastro = executor.submit(() -> tentar(() -> veiculos.cadastrar(cliente, "ABC1234", "Fiat", "Uno", 2020), prontas, inicio));
            assertTrue(prontas.await(15, TimeUnit.SECONDS)); inicio.countDown();
            assertNotEquals(exclusao.get(30, TimeUnit.SECONDS), cadastro.get(30, TimeUnit.SECONDS));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM veiculo v LEFT JOIN cliente c ON c.id = v.cliente_id WHERE c.id IS NULL", Integer.class));
        }
    }

    @Test
    void concorrenciaEntreExcluirVeiculoEAbrirOsPreservaIntegridade() throws Exception {
        UUID cliente = cadastrarLegado("Ana", "52998224725", "ana@example.com");
        UUID veiculo = veiculos.cadastrar(cliente, "ABC1234", "Fiat", "Uno", 2020).id();
        UUID servico = UUID.randomUUID();
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Revisão", 10);
        CountDownLatch prontas = new CountDownLatch(2), inicio = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var exclusao = executor.submit(() -> tentar(() -> veiculos.excluir(cliente, veiculo), prontas, inicio));
            var abertura = executor.submit(() -> tentar(() -> ordens.receber(cliente, veiculo, List.of(servico)), prontas, inicio));
            assertTrue(prontas.await(15, TimeUnit.SECONDS)); inicio.countDown();
            assertNotEquals(exclusao.get(30, TimeUnit.SECONDS), abertura.get(30, TimeUnit.SECONDS));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ordem_servico o LEFT JOIN veiculo v ON v.id = o.veiculo_id WHERE v.id IS NULL", Integer.class));
        }
    }

    @Test
    void contaVinculadaImpedeExclusaoEPreservaClienteEConta() throws Exception {
        UUID cliente = clientes.cadastrar("Ana", "52998224725", "ana@example.com", null,
                "ana.cliente", "senha-inicial-segura").id();
        mvc.perform(delete("/api/clientes/" + cliente)
                        .with(jwt().authorities(new SimpleGrantedAuthority("cliente:excluir"))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CADASTRO_VINCULADO"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM cliente WHERE id = ?", Integer.class, cliente));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM conta WHERE cliente_id = ?", Integer.class, cliente));
    }

    private UUID cadastrarLegado(String nome, String documento, String email) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id, nome, documento, email) VALUES (?, ?, ?, ?)", id, nome, documento, email);
        return id;
    }

    private boolean tentar(Runnable operacao, CountDownLatch prontas, CountDownLatch inicio) throws InterruptedException {
        prontas.countDown();
        if (!inicio.await(15, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
        try { operacao.run(); return true; }
        catch (CadastroVinculadoException | IllegalArgumentException erro) { return false; }
    }
}
