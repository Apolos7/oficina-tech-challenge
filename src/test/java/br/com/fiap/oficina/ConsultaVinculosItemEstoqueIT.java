package br.com.fiap.oficina;

import br.com.fiap.oficina.application.ordemservico.DadosVinculoItemEstoque;
import br.com.fiap.oficina.application.port.in.ConsultaOrdensDeServico;
import br.com.fiap.oficina.application.port.in.GestaoEstoque;
import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.domain.ItemDoServico;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.ValidacaoCpfCnpj;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class ConsultaVinculosItemEstoqueIT {
    private static final String SCHEMA = "vinculos_" + UUID.randomUUID().toString().replace("-", "");
    private static final String ESCOPO_ESTOQUE = "estoque:consultar";
    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GestaoEstoque estoque;
    @Autowired private GestaoOrdensDeServico ordens;
    @Autowired private GestaoItensDaOrdemDeServico itens;
    @Autowired private RepositorioOrdensDeServico repositorio;
    @Autowired private ConsultaOrdensDeServico consulta;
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
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void consultaMultiplasOrdensEItensPreservandoCanceladosSemAlterarEstado() throws Exception {
        UUID clienteId = UUID.randomUUID();
        UUID veiculoId = UUID.randomUUID();
        cadastrarClienteEVeiculo(clienteId, veiculoId);
        UUID servicoCatalogo1 = cadastrarServico("Reparo A");
        UUID servicoCatalogo2 = cadastrarServico("Reparo B");
        UUID itemEstoqueId = estoque.cadastrar("Filtro", ItemEstoque.Tipo.PECA, 10).id();

        UUID primeiraOrdem = criarOrdem(clienteId, veiculoId, List.of(servicoCatalogo1, servicoCatalogo2));
        List<UUID> servicosDaPrimeiraOrdem = repositorio.buscarPorId(primeiraOrdem).orElseThrow().servicos().stream()
                .map(servico -> servico.id()).toList();
        UUID itemCancelado = itens.adicionar(primeiraOrdem, servicosDaPrimeiraOrdem.getFirst(), itemEstoqueId,
                1, BigDecimal.ONE).id();
        UUID itemReservadoNaPrimeiraOrdem = itens.adicionar(primeiraOrdem, servicosDaPrimeiraOrdem.getLast(),
                itemEstoqueId, 2, new BigDecimal("2.50")).id();
        itens.cancelar(primeiraOrdem, servicosDaPrimeiraOrdem.getFirst(), itemCancelado);

        UUID segundaOrdem = criarOrdem(clienteId, veiculoId, List.of(servicoCatalogo1));
        UUID servicoDaSegundaOrdem = repositorio.buscarPorId(segundaOrdem).orElseThrow().servicos().getFirst().id();
        UUID itemReservadoNaSegundaOrdem = itens.adicionar(segundaOrdem, servicoDaSegundaOrdem, itemEstoqueId,
                1, BigDecimal.ONE).id();

        int quantidadeAntes = jdbc.queryForObject("SELECT quantidade_disponivel FROM item_estoque WHERE id = ?",
                Integer.class, itemEstoqueId);
        Map<UUID, String> estadosAntes = estadosDosItens(itemCancelado, itemReservadoNaPrimeiraOrdem,
                itemReservadoNaSegundaOrdem);
        Map<UUID, String> estadosDasOrdensAntes = estadosDasOrdens(primeiraOrdem, segundaOrdem);

        List<DadosVinculoItemEstoque> vinculos = consulta.consultarVinculosDoItemEstoque(itemEstoqueId)
                .orElseThrow();

        assertEquals(3, vinculos.size());
        assertEquals(Map.of(itemCancelado, ItemDoServico.Status.CANCELADO,
                        itemReservadoNaPrimeiraOrdem, ItemDoServico.Status.RESERVADO,
                        itemReservadoNaSegundaOrdem, ItemDoServico.Status.RESERVADO),
                vinculos.stream().collect(Collectors.toMap(DadosVinculoItemEstoque::itemDoServicoId,
                        DadosVinculoItemEstoque::statusItem)));
        assertEquals(2, vinculos.stream().map(DadosVinculoItemEstoque::ordemServicoId).distinct().count());
        assertTrue(vinculos.stream().allMatch(vinculo -> vinculo.statusOrdem() != null
                && vinculo.servicoDaOsId() != null && vinculo.servicoId() != null
                && !vinculo.descricaoServico().isBlank() && !vinculo.adicional()
                && vinculo.situacaoOrcamentaria() != null && vinculo.situacaoExecucao() != null));

        mvc.perform(get("/api/estoque/{id}/vinculos", itemEstoqueId).with(jwt().authorities(
                        new SimpleGrantedAuthority(ESCOPO_ESTOQUE))))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$[*].itemDoServicoId").value(containsInAnyOrder(
                        itemCancelado.toString(), itemReservadoNaPrimeiraOrdem.toString(),
                        itemReservadoNaSegundaOrdem.toString())))
                .andExpect(jsonPath("$[*].statusItem").value(containsInAnyOrder(
                        "CANCELADO", "RESERVADO", "RESERVADO")))
                .andExpect(jsonPath("$[*].ordemServicoId").value(containsInAnyOrder(
                        primeiraOrdem.toString(), primeiraOrdem.toString(), segundaOrdem.toString())));

        int quantidadeDepois = jdbc.queryForObject("SELECT quantidade_disponivel FROM item_estoque WHERE id = ?",
                Integer.class, itemEstoqueId);
        assertEquals(quantidadeAntes, quantidadeDepois);
        assertEquals(estadosAntes, estadosDosItens(itemCancelado, itemReservadoNaPrimeiraOrdem,
                itemReservadoNaSegundaOrdem));
        assertEquals(estadosDasOrdensAntes, estadosDasOrdens(primeiraOrdem, segundaOrdem));
    }

    @Test
    void diferenciaItemExistenteSemVinculosDeItemInexistenteEProtegeAConsulta() throws Exception {
        UUID itemSemVinculos = estoque.cadastrar("Óleo", ItemEstoque.Tipo.INSUMO, 0).id();

        assertEquals(List.of(), consulta.consultarVinculosDoItemEstoque(itemSemVinculos).orElseThrow());
        assertTrue(consulta.consultarVinculosDoItemEstoque(UUID.randomUUID()).isEmpty());

        mvc.perform(get("/api/estoque/{id}/vinculos", itemSemVinculos).with(jwt().authorities(
                        new SimpleGrantedAuthority(ESCOPO_ESTOQUE))))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/estoque/{id}/vinculos", UUID.randomUUID()).with(jwt().authorities(
                        new SimpleGrantedAuthority(ESCOPO_ESTOQUE))))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ITEM_ESTOQUE_NAO_ENCONTRADO"));
        mvc.perform(get("/api/estoque/nao-uuid/vinculos").with(jwt().authorities(
                        new SimpleGrantedAuthority(ESCOPO_ESTOQUE))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REQUISICAO_INVALIDA"));
        mvc.perform(get("/api/estoque/{id}/vinculos", itemSemVinculos).with(jwt().authorities(
                        new SimpleGrantedAuthority("ordem:consultar"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/api/estoque/{id}/vinculos")))
                .andExpect(content().string(containsString(
                        "Consultar ordens e itens de serviço associados ao item de estoque")));
    }

    private Map<UUID, String> estadosDosItens(UUID... ids) {
        return jdbc.query("SELECT id, status FROM item_do_servico WHERE id IN (?, ?, ?)",
                        (rs, n) -> Map.entry(rs.getObject("id", UUID.class), rs.getString("status")),
                        (Object[]) ids)
                .stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private Map<UUID, String> estadosDasOrdens(UUID... ids) {
        return jdbc.query("SELECT id, status FROM ordem_servico WHERE id IN (?, ?)",
                        (rs, n) -> Map.entry(rs.getObject("id", UUID.class), rs.getString("status")),
                        (Object[]) ids)
                .stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private void cadastrarClienteEVeiculo(UUID clienteId, UUID veiculoId) {
        String documento = documentoValido();
        String placa = "ABC" + String.format("%04d", Math.floorMod(UUID.randomUUID().hashCode(), 10_000));
        jdbc.update("INSERT INTO cliente (id, nome, documento, email) VALUES (?, ?, ?, ?)", clienteId,
                "Joana", documento, "joana-" + clienteId + "@example.com");
        jdbc.update("INSERT INTO veiculo (id, cliente_id, placa, marca, modelo, ano) VALUES (?, ?, ?, ?, ?, ?)",
                veiculoId, clienteId, placa, "Fiat", "Uno", 2020);
    }

    private UUID cadastrarServico(String descricao) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO servico (id, descricao, preco) VALUES (?, ?, ?)", id, descricao, BigDecimal.TEN);
        return id;
    }

    private UUID criarOrdem(UUID clienteId, UUID veiculoId, List<UUID> servicos) {
        UUID ordemId = ordens.receber(clienteId, veiculoId, servicos);
        ordens.iniciarDiagnostico(ordemId);
        return ordemId;
    }

    private String documentoValido() {
        int inicio = 100_000_000 + Math.floorMod(UUID.randomUUID().hashCode(), 900_000_000);
        for (int deslocamento = 0; deslocamento < 900_000_000; deslocamento++) {
            int candidato = 100_000_000 + (inicio - 100_000_000 + deslocamento) % 900_000_000;
            String documento = "00" + candidato;
            if (ValidacaoCpfCnpj.cpfValido(documento)) return documento;
        }
        throw new IllegalStateException("Não foi possível gerar documento de teste");
    }
}
