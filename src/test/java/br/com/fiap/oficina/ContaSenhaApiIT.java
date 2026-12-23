package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoClientes;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ContaSenhaApiIT {
    private static final String SCHEMA = "senha_" + UUID.randomUUID().toString().replace("-", "");

    @Autowired private WebApplicationContext contexto;
    @Autowired private GestaoContas gestaoContas;
    @Autowired private GestaoClientes gestaoClientes;
    @Autowired private JdbcTemplate jdbc;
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
    void prepara() {
        mvc = webAppContextSetup(contexto).apply(springSecurity()).build();
        jdbc.update("DELETE FROM conta_papel");
        jdbc.update("DELETE FROM conta");
        jdbc.update("DELETE FROM cliente");
    }

    @AfterAll
    void removeEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS \"" + SCHEMA + "\" CASCADE");
    }

    @Test
    void exigeTrocaParaContaAdministrativaEClienteEAposTrocaRestauraEscopos() throws Exception {
        String senhaInicial = "SenhaInicialSegura123";
        gestaoContas.criar("administradora", senhaInicial, List.of("ADMINISTRADOR"));
        gestaoClientes.cadastrar("Ana", "52998224725", "ana@example.com", null, "cliente-ana", senhaInicial);

        assertTrue(gestaoContas.senhaInicialPendente("administradora"));
        assertTrue(gestaoContas.senhaInicialPendente("cliente-ana"));

        String loginAdmin = login("administradora", senhaInicial);
        String loginCliente = login("cliente-ana", senhaInicial);
        assertContaComTrocaPendente(loginAdmin);
        assertContaComTrocaPendente(loginCliente);

        String tokenInicial = campoTexto(loginAdmin, "tokenAcesso");
        mvc.perform(get("/api/administracao/contas").header("Authorization", "Bearer " + tokenInicial))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/contas/senha").header("Authorization", "Bearer " + tokenInicial)
                        .contentType("application/json").content("{\"senhaNova\":\"curta\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/administracao/contas").header("Authorization", "Bearer " + tokenInicial))
                .andExpect(status().isForbidden());

        MvcResult troca = mvc.perform(put("/api/contas/senha").header("Authorization", "Bearer " + tokenInicial)
                        .contentType("application/json").content("{\"senhaNova\":\"SenhaNovaSegura456\"}"))
                .andExpect(status().isOk()).andReturn();
        String tokenAtualizado = troca.getResponse().getContentAsString();
        assertFalse(campoBooleano(tokenAtualizado, "trocaSenhaObrigatoria"));
        assertTrue(tokenAtualizado.contains("conta:consultar"));
        assertEquals(200, mvc.perform(get("/api/administracao/contas")
                        .header("Authorization", "Bearer " + campoTexto(tokenAtualizado, "tokenAcesso")))
                .andReturn().getResponse().getStatus());
        mvc.perform(get("/api/administracao/contas").header("Authorization", "Bearer " + tokenInicial))
                .andExpect(status().isForbidden());

        String novoLogin = login("administradora", "SenhaNovaSegura456");
        assertFalse(campoBooleano(novoLogin, "trocaSenhaObrigatoria"));
        assertTrue(novoLogin.contains("conta:consultar"));
    }

    @Test
    void rejeitaSenhaAtualSemLiberarOutrasOperacoes() throws Exception {
        String senhaInicial = "SenhaInicialSegura123";
        gestaoContas.criar("administradora", senhaInicial, List.of("ADMINISTRADOR"));
        String token = campoTexto(login("administradora", senhaInicial), "tokenAcesso");

        mvc.perform(put("/api/contas/senha").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"senhaNova\":\"SenhaInicialSegura123\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/administracao/contas").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        assertTrue(campoBooleano(login("administradora", senhaInicial), "trocaSenhaObrigatoria"));
    }

    @Test
    void documentaContratoDeTrocaNoOpenApi() throws Exception {
        MvcResult resposta = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
        String documento = resposta.getResponse().getContentAsString();
        assertTrue(documento.contains("/api/contas/senha"));
        assertTrue(documento.contains("senhaNova"));
        assertTrue(documento.contains("trocaSenhaObrigatoria"));
    }

    private String login(String nomeUsuario, String senha) throws Exception {
        String requisicao = "{\"nomeUsuario\":\"" + nomeUsuario + "\",\"senha\":\"" + senha + "\"}";
        MvcResult resultado = mvc.perform(post("/api/autenticacao/login").contentType("application/json")
                        .content(requisicao))
                .andExpect(status().isOk()).andReturn();
        return resultado.getResponse().getContentAsString();
    }

    private void assertContaComTrocaPendente(String login) {
        assertTrue(campoBooleano(login, "trocaSenhaObrigatoria"));
        assertTrue(login.contains("conta:alterar-propria-senha"), login);
        assertTrue(login.contains("\"papeis\":[]"));
    }

    private String campoTexto(String json, String nome) {
        Matcher matcher = Pattern.compile("\\\"" + nome + "\\\":\\\"([^\\\"]*)\\\"").matcher(json);
        if (!matcher.find()) throw new AssertionError("Campo ausente: " + nome);
        return matcher.group(1);
    }

    private boolean campoBooleano(String json, String nome) {
        Matcher matcher = Pattern.compile("\\\"" + nome + "\\\":(true|false)").matcher(json);
        if (!matcher.find()) throw new AssertionError("Campo ausente: " + nome);
        return Boolean.parseBoolean(matcher.group(1));
    }
}
