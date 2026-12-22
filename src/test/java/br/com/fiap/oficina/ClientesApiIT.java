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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

@SpringBootTest
class ClientesApiIT {
    private static final String SCHEMA = "api_" + UUID.randomUUID().toString().replace("-", "");
    private static final String CLIENTE = """
            {"nome":"Ana","documento":"529.982.247-25","email":"ana@example.com","telefone":"71999999999",\
            "nomeUsuario":"cliente-ana","senhaInicial":"SenhaInicialSegura123"}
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
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        jdbc.update("DELETE FROM conta_papel");
        jdbc.update("DELETE FROM conta");
        jdbc.update("DELETE FROM cliente");
    }

    @Test
    void cadastraEConsultaCliente() throws Exception {
        var criado = post(CLIENTE);
        assertEquals(201, criado.getResponse().getStatus());
        assertTrue(criado.getResponse().getContentAsString().contains("\"documento\":\"52998224725\""));
        assertFalse(criado.getResponse().getContentAsString().contains("senhaInicial"));
        assertFalse(criado.getResponse().getContentAsString().contains("SenhaInicialSegura123"));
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
    void recusaNomeDeUsuarioDuplicadoSemPersistirSegundoCliente() throws Exception {
        assertEquals(201, post(CLIENTE).getResponse().getStatus());

        var resposta = post("""
                {"nome":"Bia","documento":"04252011000110","email":"bia@example.com","telefone":null,
                "nomeUsuario":" CLIENTE-ANA ","senhaInicial":"SenhaInicialSegura123"}
                """);

        verificaErro(resposta, 409, "NOME_USUARIO_DUPLICADO");
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM cliente", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM conta", Integer.class));
    }

    @Test
    void atualizaClientePreservandoDocumento() throws Exception {
        post(CLIENTE);
        UUID id = jdbc.queryForObject("SELECT id FROM cliente WHERE documento = ?", UUID.class, "52998224725");
        var atualizado = put("/api/clientes/" + id,
                "{\"nome\":\"Ana Silva\",\"email\":\"silva@example.com\",\"telefone\":null}");

        assertEquals(200, atualizado.getResponse().getStatus());
        assertEquals("no-store", atualizado.getResponse().getHeader("Cache-Control"));
        String corpo = atualizado.getResponse().getContentAsString();
        assertTrue(corpo.contains("\"nome\":\"Ana Silva\""));
        assertTrue(corpo.contains("\"documento\":\"52998224725\""));
        assertTrue(corpo.contains("\"email\":\"silva@example.com\""));
        assertTrue(corpo.contains("\"telefone\":null"));
        assertEquals(corpo, get("/api/clientes?documento=52998224725").getResponse().getContentAsString());
    }

    @Test
    void rejeitaAtualizacaoInvalidaSemAlterarCliente() throws Exception {
        post(CLIENTE);
        UUID id = jdbc.queryForObject("SELECT id FROM cliente WHERE documento = ?", UUID.class, "52998224725");
        String original = get("/api/clientes?documento=52998224725").getResponse().getContentAsString();

        verificaErro(put("/api/clientes/" + id,
                "{\"nome\":\"Outro nome\",\"email\":\"invalido\",\"telefone\":\"71999999999\"}"), 400, "DADOS_INVALIDOS");
        verificaErro(put("/api/clientes/" + id, "{"), 400, "REQUISICAO_INVALIDA");
        verificaErro(put("/api/clientes/invalido", "{}"), 400, "REQUISICAO_INVALIDA");
        verificaErro(put("/api/clientes/" + UUID.randomUUID(),
                "{\"nome\":\"Ana\",\"email\":\"ana@example.com\"}"), 404, "CLIENTE_NAO_ENCONTRADO");
        assertEquals(original, get("/api/clientes?documento=52998224725").getResponse().getContentAsString());
    }

    @Test
    void publicaContratoOpenApi() throws Exception {
        var resposta = get(url("/v3/api-docs"));
        assertEquals(200, resposta.getResponse().getStatus());
        assertTrue(resposta.getResponse().getContentAsString().contains("/api/clientes"));
        assertTrue(resposta.getResponse().getContentAsString().contains("/api/clientes/{id}"));
        assertTrue(resposta.getResponse().getContentAsString().contains("Atualizar cliente"));
        assertTrue(resposta.getResponse().getContentAsString().contains("nomeUsuario"));
        assertTrue(resposta.getResponse().getContentAsString().contains("senhaInicial"));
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
                .with(jwt().authorities(new SimpleGrantedAuthority("cliente:cadastrar")))
                .contentType("application/json").content(corpo)).andReturn();
    }

    private MvcResult get(String endereco) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get(endereco)
                .with(jwt().authorities(new SimpleGrantedAuthority("cliente:consultar")))).andReturn();
    }

    private MvcResult put(String endereco, String corpo) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.put(endereco)
                .with(jwt().authorities(new SimpleGrantedAuthority("cliente:atualizar")))
                .contentType("application/json").content(corpo)).andReturn();
    }

    private String url(String caminho) {
        return caminho;
    }
}
