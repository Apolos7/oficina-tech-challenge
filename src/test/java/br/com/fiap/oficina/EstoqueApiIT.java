package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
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
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@WithMockUser(authorities = {"estoque:cadastrar", "estoque:consultar", "estoque:atualizar",
        "estoque:registrar-entrada", "estoque:excluir"})
class EstoqueApiIT {
    private static final String SCHEMA = "api_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GestaoOrdensDeServico ordens;
    @Autowired private GestaoItensDaOrdemDeServico itens;
    @Autowired private RepositorioOrdensDeServico repositorio;
    private MockMvc mvc;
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
        jdbc.update("DELETE FROM pendencia_estoque");
        jdbc.update("DELETE FROM item_do_servico");
        jdbc.update("DELETE FROM servico_os");
        jdbc.update("DELETE FROM ordem_servico");
        jdbc.update("DELETE FROM item_estoque");
        jdbc.update("DELETE FROM veiculo");
        jdbc.update("DELETE FROM cliente");
        jdbc.update("DELETE FROM servico");
    }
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
    void impedeExcluirItemVinculadoMesmoComSaldoZero() throws Exception {
        var criado = mvc.perform(post("/api/estoque").contentType("application/json")
                .content("{\"descricao\":\"Filtro\",\"tipo\":\"PECA\",\"quantidadeInicial\":1}"))
                .andExpect(status().isCreated()).andReturn();
        String local = criado.getResponse().getHeader("Location");
        UUID estoqueId = jdbc.queryForObject("SELECT id FROM item_estoque", UUID.class);
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Ana", "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "ABC1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico));
        ordens.iniciarDiagnostico(ordem);
        UUID servicoOs = repositorio.buscarPorId(ordem).orElseThrow().servicos().getFirst().id();
        itens.adicionar(ordem, servicoOs, estoqueId, 1, BigDecimal.ONE);

        mvc.perform(get(local)).andExpect(status().isOk()).andExpect(jsonPath("$.quantidadeDisponivel").value(0));
        mvc.perform(delete(local)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ITEM_ESTOQUE_VINCULADO"));
        mvc.perform(get(local)).andExpect(status().isOk());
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
