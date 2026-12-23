package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoContas;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class ConsultaEstoqueMecanicoApiIT {
    private static final String SCHEMA = "estoque_mecanico_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private WebApplicationContext context;
    @Autowired private GestaoContas contas;
    @Autowired private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }

    @Test
    void listaEstoqueComContasReaisSemConcederOutrasOperacoes() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        UUID item = UUID.randomUUID();
        jdbc.update("INSERT INTO item_estoque (id, descricao, tipo, quantidade_disponivel) VALUES (?, ?, ?, ?)",
                item, "Filtro", "PECA", 3);
        String mecanico = autenticar(mvc, "mecanico", "MECANICO");
        String estoquista = autenticar(mvc, "estoquista", "ESTOQUISTA");
        String atendente = autenticar(mvc, "atendente", "ATENDENTE");

        mvc.perform(get("/api/estoque")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/estoque").header("Authorization", mecanico))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(item.toString()))
                .andExpect(jsonPath("$[0].quantidadeDisponivel").value(3));
        mvc.perform(get("/api/estoque").header("Authorization", estoquista)).andExpect(status().isOk());
        mvc.perform(get("/api/estoque").header("Authorization", atendente)).andExpect(status().isForbidden());

        String itemUrl = "/api/estoque/" + item;
        mvc.perform(get(itemUrl).header("Authorization", mecanico)).andExpect(status().isForbidden());
        mvc.perform(get(itemUrl + "/vinculos").header("Authorization", mecanico)).andExpect(status().isForbidden());
        mvc.perform(get(itemUrl).header("Authorization", estoquista)).andExpect(status().isOk());
        mvc.perform(get(itemUrl + "/vinculos").header("Authorization", estoquista)).andExpect(status().isOk());
        mvc.perform(post("/api/estoque").header("Authorization", mecanico).contentType("application/json")
                .content("{\"descricao\":\"Peça\",\"tipo\":\"PECA\",\"quantidadeInicial\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(put(itemUrl).header("Authorization", mecanico).contentType("application/json")
                .content("{\"descricao\":\"Alterado\"}")).andExpect(status().isForbidden());
        mvc.perform(post(itemUrl + "/entradas").header("Authorization", mecanico).contentType("application/json")
                .content("{\"quantidade\":1}")).andExpect(status().isForbidden());
        mvc.perform(delete(itemUrl).header("Authorization", mecanico)).andExpect(status().isForbidden());
        assertEquals(3, jdbc.queryForObject("SELECT quantidade_disponivel FROM item_estoque WHERE id = ?", Integer.class, item));
        assertEquals("Filtro", jdbc.queryForObject("SELECT descricao FROM item_estoque WHERE id = ?", String.class, item));

        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/estoque'].get.description").value(
                        "Exige estoque:listar ou estoque:consultar. Retorna itens e saldos disponíveis."))
                .andExpect(jsonPath("$.paths['/api/estoque'].get.responses['403']").exists());
    }

    private String autenticar(MockMvc mvc, String nome, String papel) throws Exception {
        contas.criar(nome, "SenhaInicialSegura123", List.of(papel));
        contas.alterarPropriaSenha(nome, "SenhaNovaSegura456");
        String resposta = mvc.perform(post("/api/autenticacao/login").contentType("application/json")
                        .content("{\"nomeUsuario\":\"" + nome + "\",\"senha\":\"SenhaNovaSegura456\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Matcher token = Pattern.compile("\\\"tokenAcesso\\\":\\\"([^\\\"]+)\\\"").matcher(resposta);
        if (!token.find()) throw new AssertionError("Token ausente na resposta de autenticação");
        return "Bearer " + token.group(1);
    }
}
