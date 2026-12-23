package br.com.fiap.oficina;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@WithMockUser(authorities = {"veiculo:cadastrar", "veiculo:consultar", "veiculo:atualizar"})
class VeiculosApiIT {
    private static final String SCHEMA = "api_" + UUID.randomUUID().toString().replace("-", "");
    private static final String VEICULO = "{\"placa\":\"ABC1234\",\"marca\":\"Fiat\",\"modelo\":\"Uno\",\"ano\":2020}";
    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    private MockMvc mvc;
    private UUID cliente;

    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry p) {
        p.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        p.add("spring.flyway.schemas", () -> SCHEMA);
        p.add("spring.flyway.default-schema", () -> SCHEMA);
        p.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }
    @BeforeEach
    void prepara() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM veiculo");
        jdbc.update("DELETE FROM cliente");
        cliente = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id, nome, documento, email) VALUES (?, ?, ?, ?)", cliente, "Ana", "52998224725", "ana@example.com");
    }
    @Test
    void cadastraConsultaEAtualiza() throws Exception {
        mvc.perform(post("/api/clientes/" + cliente + "/veiculos").contentType("application/json").content(VEICULO))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.clienteId").value(cliente.toString()));
        UUID id = jdbc.queryForObject("SELECT id FROM veiculo WHERE placa = 'ABC1234'", UUID.class);
        mvc.perform(get("/api/veiculos?placa=ABC1234")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id.toString()));
        mvc.perform(put("/api/clientes/" + cliente + "/veiculos/" + id).contentType("application/json")
                .content("{\"placa\":\"DEF1234\",\"marca\":\"VW\",\"modelo\":\"Gol\",\"ano\":2021}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.placa").value("DEF1234"));
        mvc.perform(get("/api/veiculos?placa=ABC1234")).andExpect(status().isNotFound());
    }
    @Test
    void trataErrosEDocumenta() throws Exception {
        String rota = "/api/clientes/" + cliente + "/veiculos";
        mvc.perform(post(rota).contentType("application/json").content(VEICULO)).andExpect(status().isCreated());
        mvc.perform(post(rota).contentType("application/json").content(VEICULO)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLACA_DUPLICADA"));
        mvc.perform(post(rota).contentType("application/json").content("{\"placa\":\"invalida\",\"marca\":\"X\",\"modelo\":\"Y\",\"ano\":2020}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/veiculos").param("placa", "invalida"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
        mvc.perform(get("/api/veiculos").param("placa", "XYZ1234"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("VEICULO_NAO_ENCONTRADO"));
        mvc.perform(post("/api/clientes/" + UUID.randomUUID() + "/veiculos").contentType("application/json").content(VEICULO.replace("ABC1234", "XYZ1234")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CLIENTE_NAO_ENCONTRADO"));
        mvc.perform(put(rota + "/" + UUID.randomUUID()).contentType("application/json").content(VEICULO))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("VEICULO_NAO_ENCONTRADO"));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("/api/veiculos")));
    }
}
