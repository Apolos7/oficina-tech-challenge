package br.com.fiap.oficina;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ClientesApiIT {
    private static final String SCHEMA = "api_" + UUID.randomUUID().toString().replace("-", "");
    private static final String CLIENTE = """
            {"nome":"Ana","documento":"529.982.247-25","email":"ana@example.com","telefone":"71999999999"}
            """;

    @Autowired private WebApplicationContext context;
    private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }

    @BeforeEach
    void limpaClientes() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM cliente");
    }

    @Test
    void cadastraEConsultaCliente() throws Exception {
        var criado = post(CLIENTE);
        assertEquals(201, criado.getResponse().getStatus());
        assertTrue(criado.getResponse().getContentAsString().contains("\"documento\":\"52998224725\""));
        assertTrue(criado.getResponse().getContentAsString().contains("\"id\":"));
        assertEquals("no-store", criado.getResponse().getHeader("Cache-Control"));
        var consultado = get(criado.getResponse().getHeader("Location"));
        assertEquals(200, consultado.getResponse().getStatus());
        assertEquals(criado.getResponse().getContentAsString(), consultado.getResponse().getContentAsString());
        assertEquals(200, get(url("/api/clientes?documento=529.982.247-25")).getResponse().getStatus());
    }

    @Test
    void padronizaErrosDeCadastroEConsulta() throws Exception {
        assertEquals(201, post(CLIENTE).getResponse().getStatus());
        verificaErro(post(CLIENTE), 409, "DOCUMENTO_DUPLICADO");
        verificaErro(post("{\"nome\":\"\",\"documento\":\"04252011000110\",\"email\":\"a@b.com\"}"), 400, "DADOS_INVALIDOS");
        verificaErro(post("{"), 400, "REQUISICAO_INVALIDA");
        verificaErro(get(url("/api/clientes")), 400, "REQUISICAO_INVALIDA");
        verificaErro(get(url("/api/clientes?documento=")), 400, "DADOS_INVALIDOS");
        verificaErro(get(url("/api/clientes?documento=04252011000110")), 404, "CLIENTE_NAO_ENCONTRADO");
    }

    @Test
    void publicaContratoOpenApi() throws Exception {
        var resposta = get(url("/v3/api-docs"));
        assertEquals(200, resposta.getResponse().getStatus());
        assertTrue(resposta.getResponse().getContentAsString().contains("/api/clientes"));
        assertTrue(resposta.getResponse().getContentAsString().contains("DOCUMENTO_DUPLICADO") || resposta.getResponse().getContentAsString().contains("ErroApi"));
        assertEquals(200, get(url("/swagger-ui/index.html")).getResponse().getStatus());
    }

    private void verificaErro(MvcResult resposta, int status, String code) throws Exception {
        assertEquals(status, resposta.getResponse().getStatus());
        assertTrue(resposta.getResponse().getContentAsString().contains("\"status\":" + status));
        assertTrue(resposta.getResponse().getContentAsString().contains("\"detail\":"));
        assertTrue(resposta.getResponse().getContentAsString().contains("\"code\":\"" + code + "\""));
        assertEquals("no-store", resposta.getResponse().getHeader("Cache-Control"));
    }

    private MvcResult post(String corpo) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/clientes")
                .contentType("application/json").content(corpo)).andReturn();
    }

    private MvcResult get(String endereco) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get(endereco)).andReturn();
    }

    private String url(String caminho) {
        return caminho;
    }
}
