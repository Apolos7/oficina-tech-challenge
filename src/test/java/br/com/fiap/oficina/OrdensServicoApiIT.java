package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.GestaoEstoque;
import br.com.fiap.oficina.domain.ItemEstoque;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@SpringBootTest
@WithMockUser(authorities = {"ordem:receber", "ordem:diagnosticar", "cliente:decidir-orcamento",
        "ordem:executar", "ordem:finalizar", "ordem:encerrar", "ordem:registrar-entrega"})
class OrdensServicoApiIT {
    private static final String SCHEMA = "api_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GestaoEstoque estoque;
    private MockMvc mvc;
    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry p) {
        p.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        p.add("spring.flyway.schemas", () -> SCHEMA);
        p.add("spring.flyway.default-schema", () -> SCHEMA);
        p.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }
    @BeforeEach
    void prepara() { mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build(); }
    @Test
    void conduzCicloComItemEEntrega() throws Exception {
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Ana", "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "ABC1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        UUID estoqueId = estoque.cadastrar("Filtro", ItemEstoque.Tipo.PECA, 1).id();
        mvc.perform(post("/api/ordens-servico").contentType("application/json").content("{\"clienteId\":\"" + cliente + "\",\"veiculoId\":\"" + veiculo + "\",\"servicosSolicitados\":[\"" + servico + "\"]}"))
                .andExpect(status().isCreated());
        UUID ordem = jdbc.queryForObject("SELECT id FROM ordem_servico WHERE cliente_id = ?", UUID.class, cliente);
        UUID servicoOs = jdbc.queryForObject("SELECT id FROM servico_os WHERE ordem_servico_id = ?", UUID.class, ordem);
        String raiz = "/api/ordens-servico/" + ordem;
        mvc.perform(post(raiz + "/execucao")).andExpect(status().isConflict());
        mvc.perform(post(raiz + "/entrega").contentType("application/json").content("{\"numeroOrdem\":\"" + ordem + "\",\"clienteId\":\"" + cliente + "\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post(raiz + "/diagnostico")).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/servicos/" + servicoOs + "/itens").contentType("application/json")
                .content("{\"itemEstoqueId\":\"" + estoqueId + "\",\"quantidade\":1,\"precoUnitario\":5}"))
                .andExpect(status().isCreated());
        mvc.perform(post(raiz + "/orcamento")).andExpect(status().isOk());
        mvc.perform(post(raiz + "/orcamento/aprovacao").with(usuarioCliente(cliente))).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/execucao")).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/servicos/" + servicoOs + "/execucao")).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/servicos/" + servicoOs + "/conclusao")).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/finalizacao")).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/entrega").contentType("application/json").content("{\"numeroOrdem\":\"" + ordem + "\",\"clienteId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(raiz + "/entrega").contentType("application/json").content("{\"numeroOrdem\":\"" + ordem + "\",\"clienteId\":\"" + cliente + "\"}"))
                .andExpect(status().isNoContent());
    }
    @Test
    void recusaAdicionalECancelaItemReservado() throws Exception {
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Empresa", "04252011000110", "empresa@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "XYZ1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        UUID estoqueId = estoque.cadastrar("Peça", ItemEstoque.Tipo.PECA, 2).id();
        mvc.perform(post("/api/ordens-servico").contentType("application/json").content("{\"clienteId\":\"" + cliente + "\",\"veiculoId\":\"" + veiculo + "\",\"servicosSolicitados\":[\"" + servico + "\"]}"))
                .andExpect(status().isCreated());
        UUID ordem = jdbc.queryForObject("SELECT id FROM ordem_servico WHERE cliente_id = ?", UUID.class, cliente);
        UUID servicoOs = jdbc.queryForObject("SELECT id FROM servico_os WHERE ordem_servico_id = ?", UUID.class, ordem);
        String raiz = "/api/ordens-servico/" + ordem;
        mvc.perform(post(raiz + "/diagnostico")).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/servicos/" + servicoOs + "/itens").contentType("application/json")
                .content("{\"itemEstoqueId\":\"" + estoqueId + "\",\"quantidade\":1,\"precoUnitario\":5}"))
                .andExpect(status().isCreated());
        UUID item = jdbc.queryForObject("SELECT id FROM item_do_servico WHERE servico_os_id = ?", UUID.class, servicoOs);
        mvc.perform(delete(raiz + "/servicos/" + servicoOs + "/itens/" + item)).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/orcamento")).andExpect(status().isOk());
        mvc.perform(post(raiz + "/orcamento/aprovacao").with(usuarioCliente(cliente))).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/execucao")).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/diagnostico-adicional")).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/servicos-adicionais").contentType("application/json").content("{\"servicoId\":\"" + servico + "\"}"))
                .andExpect(status().isCreated());
        UUID adicional = jdbc.queryForObject("SELECT id FROM servico_os WHERE ordem_servico_id = ? AND id <> ?", UUID.class, ordem, servicoOs);
        mvc.perform(post(raiz + "/orcamento")).andExpect(status().isOk());
        mvc.perform(post(raiz + "/servicos/" + adicional + "/recusa").with(usuarioCliente(cliente))).andExpect(status().isNoContent());
    }
    @Test
    void reprovaOrcamentoEAprovaAdicional() throws Exception {
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Maria", "11144477735", "maria@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "DEF1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        String corpo = "{\"clienteId\":\"" + cliente + "\",\"veiculoId\":\"" + veiculo + "\",\"servicosSolicitados\":[\"" + servico + "\"]}";
        mvc.perform(post("/api/ordens-servico").contentType("application/json").content(corpo)).andExpect(status().isCreated());
        UUID reprovada = jdbc.queryForObject("SELECT id FROM ordem_servico WHERE cliente_id = ?", UUID.class, cliente);
        String primeira = "/api/ordens-servico/" + reprovada;
        mvc.perform(post(primeira + "/diagnostico")).andExpect(status().isNoContent());
        mvc.perform(post(primeira + "/orcamento")).andExpect(status().isOk());
        UUID outroCliente = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", outroCliente, "Outra",
                "39053344705", "outra@example.com");
        mvc.perform(post(primeira + "/orcamento/reprovacao").with(usuarioCliente(outroCliente)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ORDEM_NAO_ENCONTRADA"));
        mvc.perform(post(primeira + "/orcamento/reprovacao").with(usuarioCliente(cliente))).andExpect(status().isNoContent());
        mvc.perform(post(primeira + "/execucao")).andExpect(status().isConflict());

        mvc.perform(post("/api/ordens-servico").contentType("application/json").content(corpo)).andExpect(status().isCreated());
        UUID ordem = jdbc.queryForObject("SELECT id FROM ordem_servico WHERE cliente_id = ? AND id <> ?", UUID.class, cliente, reprovada);
        String raiz = "/api/ordens-servico/" + ordem;
        mvc.perform(post(raiz + "/diagnostico")).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/orcamento")).andExpect(status().isOk());
        mvc.perform(post(raiz + "/orcamento/aprovacao").with(usuarioCliente(cliente))).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/execucao")).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/diagnostico-adicional")).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/servicos-adicionais").contentType("application/json").content("{\"servicoId\":\"" + servico + "\"}"))
                .andExpect(status().isCreated());
        UUID adicional = jdbc.queryForObject("SELECT id FROM servico_os WHERE ordem_servico_id = ? AND adicional = true", UUID.class, ordem);
        mvc.perform(post(raiz + "/orcamento")).andExpect(status().isOk());
        mvc.perform(post(raiz + "/servicos/" + adicional + "/aprovacao").with(usuarioCliente(cliente))).andExpect(status().isNoContent());
        mvc.perform(post(raiz + "/servicos/" + adicional + "/aprovacao").with(usuarioCliente(cliente))).andExpect(status().isConflict());
    }
    @Test
    void trataRequisicoesInvalidasEDocumenta() throws Exception {
        mvc.perform(post("/api/ordens-servico").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
        mvc.perform(post("/api/ordens-servico/invalido/diagnostico")).andExpect(status().isBadRequest());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("/api/ordens-servico")));
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/ordens-servico'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/ordens-servico/{ordemId}/diagnostico'].post.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/ordens-servico/{ordemId}/diagnostico'].post.responses['409']").exists());
    }

    private RequestPostProcessor usuarioCliente(UUID clienteId) {
        String nomeUsuario = jdbc.query("SELECT nome_usuario FROM conta WHERE cliente_id = ?",
                (rs, row) -> rs.getString("nome_usuario"), clienteId).stream().findFirst().orElseGet(() -> {
                    String novoUsuario = "cliente-" + UUID.randomUUID();
                    jdbc.update("INSERT INTO conta (id,nome_usuario,hash_senha,ativa,cliente_id) VALUES (?,?,?,TRUE,?)",
                            UUID.randomUUID(), novoUsuario, "hash-teste", clienteId);
                    return novoUsuario;
                });
        return user(nomeUsuario).authorities(new SimpleGrantedAuthority("cliente:decidir-orcamento"));
    }
}
