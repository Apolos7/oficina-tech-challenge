package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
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
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@WithMockUser(authorities = {"servico:cadastrar", "servico:consultar", "servico:atualizar", "servico:excluir"})
class ServicosApiIT {
    private static final String SCHEMA = "api_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GestaoOrdensDeServico ordens;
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
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("DELETE FROM servico_os");
        jdbc.update("DELETE FROM ordem_servico");
        jdbc.update("DELETE FROM veiculo");
        jdbc.update("DELETE FROM cliente");
        jdbc.update("DELETE FROM servico");
    }

    @Test
    void cadastraConsultaListaAtualizaEExclui() throws Exception {
        var criado = mvc.perform(post("/api/servicos").contentType("application/json").content("{\"descricao\":\"Troca de óleo\",\"preco\":50}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.descricao").value("Troca de óleo"))
                .andExpect(header().string("Cache-Control", "no-store")).andReturn();
        String local = criado.getResponse().getHeader("Location");
        mvc.perform(get(local)).andExpect(status().isOk()).andExpect(jsonPath("$.preco").value(50));
        mvc.perform(get("/api/servicos")).andExpect(status().isOk()).andExpect(jsonPath("$[0].descricao").value("Troca de óleo"));
        mvc.perform(put(local).contentType("application/json").content("{\"descricao\":\"Revisão\",\"preco\":75}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.descricao").value("Revisão"));
        mvc.perform(delete(local)).andExpect(status().isNoContent());
        mvc.perform(get(local)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("SERVICO_NAO_ENCONTRADO"));
    }

    @Test
    void impedeExcluirServicoVinculadoAOrdem() throws Exception {
        var criado = mvc.perform(post("/api/servicos").contentType("application/json")
                .content("{\"descricao\":\"Reparo\",\"preco\":50}"))
                .andExpect(status().isCreated()).andReturn();
        String local = criado.getResponse().getHeader("Location");
        UUID servico = jdbc.queryForObject("SELECT id FROM servico", UUID.class);
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Ana", "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "ABC1234", "Fiat", "Uno", 2020);
        ordens.receber(cliente, veiculo, List.of(servico));

        mvc.perform(delete(local)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SERVICO_VINCULADO"));
        mvc.perform(get(local)).andExpect(status().isOk()).andExpect(jsonPath("$.descricao").value("Reparo"));
    }

    @Test
    void trataDadosInvalidosEInexistencia() throws Exception {
        mvc.perform(post("/api/servicos").contentType("application/json").content("{\"descricao\":\"X\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
        mvc.perform(post("/api/servicos").contentType("application/json").content("{\"descricao\":\"X\",\"preco\":-1}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
        mvc.perform(get("/api/servicos/invalido")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REQUISICAO_INVALIDA"));
        mvc.perform(delete("/api/servicos/" + UUID.randomUUID())).andExpect(status().isNotFound());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("/api/servicos")));
    }
}
