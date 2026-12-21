package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoEstoque;
import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.domain.ItemEstoque;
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
@WithMockUser(authorities = "ordem:consultar")
class ConsultaOrdensApiIT {
    private static final String SCHEMA = "api_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GestaoEstoque estoque;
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
    @BeforeEach void prepara() { mvc = MockMvcBuilders.webAppContextSetup(context).build(); }
    @Test
    void listaEConsultaDetalhesStatusEOrcamento() throws Exception {
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Ana", "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "ABC1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        UUID estoqueId = estoque.cadastrar("Filtro", ItemEstoque.Tipo.PECA, 0).id();
        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico));
        ordens.iniciarDiagnostico(ordem);
        UUID servicoOs = repositorio.buscarPorId(ordem).orElseThrow().servicos().getFirst().id();
        itens.adicionar(ordem, servicoOs, estoqueId, 3, BigDecimal.ONE);
        String raiz = "/api/ordens-servico/" + ordem;
        mvc.perform(get("/api/ordens-servico").param("clienteId", cliente.toString()).param("veiculoId", veiculo.toString()).param("status", "EM_DIAGNOSTICO"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(ordem.toString()));
        mvc.perform(get(raiz)).andExpect(status().isOk()).andExpect(jsonPath("$.cliente.nome").value("Ana"))
                .andExpect(jsonPath("$.servicos[0].itens[0].quantidade").value(3)).andExpect(jsonPath("$.pendencias[0].quantidade").value(3));
        mvc.perform(get(raiz + "/status")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("EM_DIAGNOSTICO"));
        mvc.perform(get(raiz + "/orcamento")).andExpect(status().isOk()).andExpect(jsonPath("$.valorPendente").value(13));
        mvc.perform(get("/api/ordens-servico").param("clienteId", UUID.randomUUID().toString())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
    @Test
    void trataNaoEncontradoEFiltrosInvalidosEDocumenta() throws Exception {
        mvc.perform(get("/api/ordens-servico/" + UUID.randomUUID())).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ORDEM_NAO_ENCONTRADA"));
        mvc.perform(get("/api/ordens-servico").param("status", "INVALIDO")).andExpect(status().isBadRequest());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("/api/ordens-servico")));
    }
}
