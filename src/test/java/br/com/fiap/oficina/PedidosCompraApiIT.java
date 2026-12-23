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
@WithMockUser(authorities = {"pedido-compra:consultar", "pedido-compra:gerar",
        "pedido-compra:registrar-recebimento"})
class PedidosCompraApiIT {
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
    @BeforeEach
    void prepara() { mvc = MockMvcBuilders.webAppContextSetup(context).build(); }
    @Test
    void geraConsultaERecebePedidoIntegral() throws Exception {
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Ana", "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "ABC1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        UUID estoqueId = estoque.cadastrar("Filtro", ItemEstoque.Tipo.PECA, 0).id();
        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico));
        ordens.iniciarDiagnostico(ordem);
        UUID servicoOs = repositorio.buscarPorId(ordem).orElseThrow().servicos().getFirst().id();
        UUID item = itens.adicionar(ordem, servicoOs, estoqueId, 3, BigDecimal.ONE).id();
        String corpo = "{\"itemDoServicoId\":\"" + item + "\"}";
        mvc.perform(get("/api/estoque/" + estoqueId + "/pendencias")).andExpect(status().isOk()).andExpect(jsonPath("$[0].quantidade").value(3));
        mvc.perform(post("/api/pedidos-compra").contentType("application/json").content(corpo)).andExpect(status().isConflict());
        ordens.enviarOrcamento(ordem);
        ordens.aprovarOrcamento(ordem);
        var criado = mvc.perform(post("/api/pedidos-compra").contentType("application/json").content(corpo))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("AGUARDANDO_RECEBIMENTO")).andReturn();
        String local = criado.getResponse().getHeader("Location");
        mvc.perform(post("/api/pedidos-compra").contentType("application/json").content(corpo)).andExpect(status().isConflict());
        mvc.perform(get(local)).andExpect(status().isOk()).andExpect(jsonPath("$.quantidade").value(3));
        mvc.perform(post(local + "/recebimento")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RECEBIDO"));
        mvc.perform(get(local)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RECEBIDO"));
        mvc.perform(post(local + "/recebimento")).andExpect(status().isConflict());
        mvc.perform(get("/api/estoque/" + estoqueId + "/pendencias")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
    @Test
    void naoGeraCompraParaAdicionalPendenteDeAprovacao() throws Exception {
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Empresa", "04252011000110", "empresa@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "XYZ1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        UUID estoqueId = estoque.cadastrar("Peça adicional", ItemEstoque.Tipo.PECA, 0).id();
        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico));
        ordens.iniciarDiagnostico(ordem);
        ordens.enviarOrcamento(ordem);
        ordens.aprovarOrcamento(ordem);
        ordens.iniciarExecucao(ordem);
        ordens.iniciarDiagnosticoAdicional(ordem);
        UUID adicional = ordens.adicionarServicoAdicional(ordem, servico).id();
        UUID item = itens.adicionar(ordem, adicional, estoqueId, 2, BigDecimal.ONE).id();
        ordens.enviarOrcamento(ordem);
        mvc.perform(post("/api/pedidos-compra").contentType("application/json")
                .content("{\"itemDoServicoId\":\"" + item + "\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OPERACAO_INVALIDA"));
        mvc.perform(get("/api/estoque/" + estoqueId + "/pendencias"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].quantidade").value(2));
    }
    @Test
    void trataAusenciasEDocumenta() throws Exception {
        mvc.perform(get("/api/pedidos-compra/" + UUID.randomUUID())).andExpect(status().isNotFound());
        mvc.perform(get("/api/estoque/" + UUID.randomUUID() + "/pendencias")).andExpect(status().isNotFound());
        mvc.perform(post("/api/pedidos-compra").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/pedidos-compra").contentType("application/json")
                .content("{\"itemDoServicoId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RECURSO_NAO_ENCONTRADO"));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("/api/pedidos-compra")));
    }
}
