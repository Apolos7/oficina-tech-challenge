package br.com.fiap.oficina;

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
import java.util.UUID;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class NotificacoesApiIT {
    private static final String SCHEMA = "notificacoes_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    private MockMvc mvc;

    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        propriedades.add("spring.flyway.schemas", () -> SCHEMA);
        propriedades.add("spring.flyway.default-schema", () -> SCHEMA);
        propriedades.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }

    @BeforeEach
    void prepara() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void abreFluxoSseParaContaClienteAutenticada() throws Exception {
        UUID clienteId = UUID.randomUUID();
        String nomeUsuario = "cliente-" + UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", clienteId, "Ana",
                "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO conta (id,nome_usuario,hash_senha,ativa,cliente_id) VALUES (?,?,?,TRUE,?)",
                UUID.randomUUID(), nomeUsuario, "hash-teste", clienteId);

        mvc.perform(get("/api/notificacoes").accept("text/event-stream")
                        .with(user(nomeUsuario).authorities(new SimpleGrantedAuthority("notificacao:acompanhar"))))
                .andExpect(request().asyncStarted())
                .andExpect(content().contentTypeCompatibleWith("text/event-stream"));
    }

    @Test
    void exigeEscopoDeNotificacaoEContaVinculadaAoCliente() throws Exception {
        mvc.perform(get("/api/notificacoes").with(user("cliente-sem-escopo")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/notificacoes").accept("text/event-stream")
                        .with(user("conta-sem-cliente").authorities(new SimpleGrantedAuthority("notificacao:acompanhar"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void publicaContratoDoFluxoNoOpenApi() throws Exception {
        Integer escopoCliente = jdbc.queryForObject("SELECT COUNT(*) FROM papel_escopo WHERE codigo_papel = 'CLIENTE' AND codigo_escopo = 'notificacao:acompanhar'", Integer.class);
        org.junit.jupiter.api.Assertions.assertEquals(1, escopoCliente);
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/notificacoes'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/notificacoes'].get.responses['404']").exists());
    }
}
