package br.com.fiap.oficina;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class EstoqueApiIT {
    private static final String SCHEMA = "api_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    private MockMvc mvc;
    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry p) {
        p.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        p.add("spring.flyway.schemas", () -> SCHEMA);
        p.add("spring.flyway.default-schema", () -> SCHEMA);
        p.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }
    @BeforeEach
    void prepara() { mvc = MockMvcBuilders.webAppContextSetup(context).build(); jdbc.update("DELETE FROM item_estoque"); }
    @Test
    void cadastraConsultaListaAtualizaERegistraEntrada() throws Exception {
        var criado = mvc.perform(post("/api/estoque").contentType("application/json").content("{\"descricao\":\"Filtro\",\"tipo\":\"PECA\",\"quantidadeInicial\":0}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.quantidadeDisponivel").value(0)).andReturn();
        String local = criado.getResponse().getHeader("Location");
        mvc.perform(get(local)).andExpect(status().isOk()).andExpect(jsonPath("$.tipo").value("PECA"));
        mvc.perform(get("/api/estoque")).andExpect(status().isOk()).andExpect(jsonPath("$[0].descricao").value("Filtro"));
        mvc.perform(put(local).contentType("application/json").content("{\"descricao\":\"Filtro novo\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.descricao").value("Filtro novo"));
        mvc.perform(post(local + "/entradas").contentType("application/json").content("{\"quantidade\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantidadeDisponivel").value(2));
        mvc.perform(delete(local)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ITEM_ESTOQUE_VINCULADO"));
    }
    @Test
    void excluiItemSemSaldoETrataErros() throws Exception {
        var criado = mvc.perform(post("/api/estoque").contentType("application/json").content("{\"descricao\":\"Óleo\",\"tipo\":\"INSUMO\",\"quantidadeInicial\":0}"))
                .andExpect(status().isCreated()).andReturn();
        String local = criado.getResponse().getHeader("Location");
        mvc.perform(post(local + "/entradas").contentType("application/json").content("{\"quantidade\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete(local)).andExpect(status().isNoContent());
        mvc.perform(get(local)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ITEM_ESTOQUE_NAO_ENCONTRADO"));
        mvc.perform(post("/api/estoque").contentType("application/json").content("{\"descricao\":\"Peça\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("/api/estoque")));
    }
}
