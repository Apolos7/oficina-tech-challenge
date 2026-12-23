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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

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
    @BeforeEach void prepara() { mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build(); }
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

    @Test
    void clienteConsultaSomenteAsPropriasOrdensMesmoInformandoOutroClienteNoFiltro() throws Exception {
        UUID cliente = UUID.randomUUID(), outroCliente = UUID.randomUUID(), servico = UUID.randomUUID();
        UUID veiculo = criarVeiculo(cliente, "GHT1234");
        UUID outroVeiculo = criarVeiculo(outroCliente, "JKL1234");
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        UUID ordem = criarOrdem(cliente, veiculo, servico);
        UUID outraOrdem = criarOrdem(outroCliente, outroVeiculo, servico);
        RequestPostProcessor autenticacao = usuarioCliente(cliente, "ordem:consultar-propria");

        mvc.perform(get("/api/ordens-servico").param("clienteId", outroCliente.toString()).with(autenticacao))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(ordem.toString()))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/ordens-servico/" + ordem).with(autenticacao))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(ordem.toString()));
        mvc.perform(get("/api/ordens-servico/" + ordem + "/status").with(autenticacao))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AGUARDANDO_APROVACAO"));
        mvc.perform(get("/api/ordens-servico/" + ordem + "/orcamento").with(autenticacao))
                .andExpect(status().isOk());
        mvc.perform(get("/api/ordens-servico/" + outraOrdem).with(autenticacao))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ORDEM_NAO_ENCONTRADA"));
        mvc.perform(get("/api/ordens-servico/" + outraOrdem + "/status").with(autenticacao))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/ordens-servico/" + outraOrdem + "/orcamento").with(autenticacao))
                .andExpect(status().isNotFound());
    }

    private UUID criarVeiculo(UUID cliente, String placa) {
        String documento = cpfAleatorio();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Cliente",
                documento, "cliente-" + cliente + "@example.com");
        UUID veiculo = UUID.randomUUID();
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)",
                veiculo, cliente, placa, "Fiat", "Uno", 2020);
        return veiculo;
    }

    private String cpfAleatorio() {
        String base = String.format("%09d", Math.floorMod(UUID.randomUUID().getMostSignificantBits(), 1_000_000_000L));
        if (base.chars().distinct().count() == 1) return cpfAleatorio();
        int primeiroDigito = digitoCpf(base, 10);
        String parcial = base + primeiroDigito;
        return parcial + digitoCpf(parcial, 11);
    }

    private int digitoCpf(String numero, int pesoInicial) {
        int soma = 0;
        for (int indice = 0; indice < numero.length(); indice++) {
            soma += (numero.charAt(indice) - '0') * (pesoInicial - indice);
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    private UUID criarOrdem(UUID cliente, UUID veiculo, UUID servico) {
        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico));
        ordens.iniciarDiagnostico(ordem);
        ordens.enviarOrcamento(ordem);
        return ordem;
    }

    private RequestPostProcessor usuarioCliente(UUID clienteId, String escopo) {
        String nomeUsuario = jdbc.query("SELECT nome_usuario FROM conta WHERE cliente_id = ?",
                (rs, row) -> rs.getString("nome_usuario"), clienteId).stream().findFirst().orElseGet(() -> {
                    String novoUsuario = "cliente-" + UUID.randomUUID();
                    jdbc.update("INSERT INTO conta (id,nome_usuario,hash_senha,ativa,cliente_id) VALUES (?,?,?,TRUE,?)",
                            UUID.randomUUID(), novoUsuario, "hash-teste", clienteId);
                    return novoUsuario;
                });
        return user(nomeUsuario).authorities(new SimpleGrantedAuthority(escopo));
    }
}
