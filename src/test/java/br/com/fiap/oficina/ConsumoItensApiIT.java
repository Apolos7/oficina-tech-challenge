package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoEstoque;
import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import br.com.fiap.oficina.domain.ItemEstoque;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class ConsumoItensApiIT {
    private static final String SCHEMA = "api_" + UUID.randomUUID().toString().replace("-", "");

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GestaoEstoque estoque;
    @Autowired private GestaoItensDaOrdemDeServico itens;
    @Autowired private GestaoOrdensDeServico ordens;

    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }

    @Test
    void registraConsumoERecusaOperacoesInvalidasSemAlterarSaldo() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        RequestPostProcessor autorizado = jwt().authorities(new SimpleGrantedAuthority("ordem:executar"));
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID();
        UUID servicoPendente = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Ana", "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "ABC1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servicoPendente, "Revisão", 20);

        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico, servicoPendente));
        UUID servicoOs = jdbc.queryForObject("SELECT id FROM servico_os WHERE ordem_servico_id = ? AND servico_id = ?", UUID.class, ordem, servico);
        UUID pendenteOs = jdbc.queryForObject("SELECT id FROM servico_os WHERE ordem_servico_id = ? AND servico_id = ?", UUID.class, ordem, servicoPendente);
        UUID estoqueId = estoque.cadastrar("Filtro", ItemEstoque.Tipo.PECA, 2).id();
        UUID estoquePendenteId = estoque.cadastrar("Peça", ItemEstoque.Tipo.PECA, 0).id();
        ordens.iniciarDiagnostico(ordem);
        UUID item = itens.adicionar(ordem, servicoOs, estoqueId, 1, BigDecimal.ONE).id();
        UUID itemPendente = itens.adicionar(ordem, pendenteOs, estoquePendenteId, 1, BigDecimal.ONE).id();
        String raiz = "/api/ordens-servico/" + ordem + "/servicos/";
        String consumo = raiz + servicoOs + "/itens/" + item + "/consumo";

        mvc.perform(post(consumo).with(autorizado)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OPERACAO_INVALIDA"));
        assertEquals("RESERVADO", statusItem(item));
        ordens.enviarOrcamento(ordem);
        ordens.aprovarOrcamento(ordem);
        ordens.iniciarExecucao(ordem);
        ordens.iniciarExecucaoServico(ordem, servicoOs);

        mvc.perform(post(consumo)).andExpect(status().isUnauthorized());
        mvc.perform(post(consumo).with(jwt().authorities(new SimpleGrantedAuthority("ordem:consultar"))))
                .andExpect(status().isForbidden());
        assertEquals("RESERVADO", statusItem(item));
        assertEquals(1, estoque.consultar(estoqueId).orElseThrow().quantidadeDisponivel());

        mvc.perform(post(raiz + servicoOs + "/itens/" + itemPendente + "/consumo").with(autorizado))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
        mvc.perform(post(raiz + pendenteOs + "/itens/" + itemPendente + "/consumo").with(autorizado))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OPERACAO_INVALIDA"));
        mvc.perform(post(raiz + servicoOs + "/itens/invalido/consumo").with(autorizado))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REQUISICAO_INVALIDA"));
        assertEquals("RESERVADO", statusItem(item));
        assertEquals("PENDENTE", statusItem(itemPendente));
        assertEquals(1, estoque.consultar(estoqueId).orElseThrow().quantidadeDisponivel());

        mvc.perform(post(consumo).with(autorizado)).andExpect(status().isNoContent()).andExpect(header().string("Cache-Control", "no-store"));
        assertEquals("UTILIZADO", statusItem(item));
        assertEquals(1, estoque.consultar(estoqueId).orElseThrow().quantidadeDisponivel());
        mvc.perform(post(consumo).with(autorizado)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OPERACAO_INVALIDA"));
        assertEquals("UTILIZADO", statusItem(item));
        assertEquals(1, estoque.consultar(estoqueId).orElseThrow().quantidadeDisponivel());

        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/ordens-servico/{ordemId}/servicos/{servicoId}/itens/{itemId}/consumo'].post.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/ordens-servico/{ordemId}/servicos/{servicoId}/itens/{itemId}/consumo'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/ordens-servico/{ordemId}/servicos/{servicoId}/itens/{itemId}/consumo'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/ordens-servico/{ordemId}/servicos/{servicoId}/itens/{itemId}/consumo'].post.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/ordens-servico/{ordemId}/servicos/{servicoId}/itens/{itemId}/consumo'].post.responses['409']").exists());
    }

    private String statusItem(UUID itemId) {
        return jdbc.queryForObject("SELECT status FROM item_do_servico WHERE id = ?", String.class, itemId);
    }
}
