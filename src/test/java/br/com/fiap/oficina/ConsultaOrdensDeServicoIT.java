package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.in.ConsultaOrdensDeServico;
import br.com.fiap.oficina.application.port.in.GestaoEstoque;
import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.OrdemDeServico;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ConsultaOrdensDeServicoIT {
    private static final String SCHEMA = "consulta_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired private JdbcTemplate jdbc;
    @Autowired private GestaoEstoque estoque;
    @Autowired private GestaoOrdensDeServico ordens;
    @Autowired private GestaoItensDaOrdemDeServico itens;
    @Autowired private RepositorioOrdensDeServico repositorio;
    @Autowired private ConsultaOrdensDeServico consulta;
    @DynamicPropertySource
    static void configuraEsquema(DynamicPropertyRegistry p) {
        p.add("spring.datasource.url", () -> "jdbc:h2:mem:oficina_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
        p.add("spring.flyway.schemas", () -> SCHEMA);
        p.add("spring.flyway.default-schema", () -> SCHEMA);
        p.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }
    @Test
    void consultaDetalhesPendenciasEFiltraSemAlterarEstado() {
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Ana", "52998224725", "ana@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "ABC1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        UUID estoqueId = estoque.cadastrar("Filtro", ItemEstoque.Tipo.PECA, 0).id();
        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico));
        ordens.iniciarDiagnostico(ordem);
        UUID servicoOs = repositorio.buscarPorId(ordem).orElseThrow().servicos().getFirst().id();
        UUID item = itens.adicionar(ordem, servicoOs, estoqueId, 3, BigDecimal.ONE).id();
        var dados = consulta.consultar(ordem).orElseThrow();
        assertEquals("Ana", dados.cliente().nome());
        assertEquals("ABC1234", dados.veiculo().placa());
        assertEquals(OrdemDeServico.Status.EM_DIAGNOSTICO, dados.status());
        assertEquals(item, dados.servicos().getFirst().itens().getFirst().id());
        assertEquals(3, dados.pendencias().getFirst().quantidade());
        assertEquals(0, new BigDecimal("13").compareTo(dados.orcamento().valorPendente()));
        assertEquals(1, consulta.listar(cliente, veiculo, OrdemDeServico.Status.EM_DIAGNOSTICO).size());
        assertTrue(consulta.listar(UUID.randomUUID(), null, null).isEmpty());
        assertTrue(consulta.listar(null, null, OrdemDeServico.Status.ENTREGUE).isEmpty());
        assertTrue(consulta.consultar(UUID.randomUUID()).isEmpty());
        assertEquals(OrdemDeServico.Status.EM_DIAGNOSTICO, repositorio.buscarPorId(ordem).orElseThrow().status());
    }

    @Test
    void consultaOrdemSemServicosEOrdemComAdicional() {
        UUID cliente = UUID.randomUUID(), veiculo = UUID.randomUUID(), servico = UUID.randomUUID(), vazia = UUID.randomUUID();
        jdbc.update("INSERT INTO cliente (id,nome,documento,email) VALUES (?,?,?,?)", cliente, "Empresa", "04252011000110", "empresa@example.com");
        jdbc.update("INSERT INTO veiculo (id,cliente_id,placa,marca,modelo,ano) VALUES (?,?,?,?,?,?)", veiculo, cliente, "XYZ1234", "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id,descricao,preco) VALUES (?,?,?)", servico, "Reparo", 10);
        jdbc.update("INSERT INTO ordem_servico (id,cliente_id,veiculo_id,status,orcamento_enviado,decisao_inicial_registrada,rodada_adicional_em_avaliacao) VALUES (?,?,?,'RECEBIDA',false,false,false)", vazia, cliente, veiculo);

        var semServicos = consulta.consultar(vazia).orElseThrow();
        assertTrue(semServicos.servicos().isEmpty());
        assertTrue(semServicos.pendencias().isEmpty());
        assertEquals(0, BigDecimal.ZERO.compareTo(semServicos.orcamento().valorPendente()));

        UUID ordem = ordens.receber(cliente, veiculo, List.of(servico));
        ordens.iniciarDiagnostico(ordem);
        ordens.enviarOrcamento(ordem);
        ordens.aprovarOrcamento(ordem);
        ordens.iniciarExecucao(ordem);
        ordens.iniciarDiagnosticoAdicional(ordem);
        var adicional = ordens.adicionarServicoAdicional(ordem, servico);
        UUID estoqueId = estoque.cadastrar("Peça adicional", ItemEstoque.Tipo.PECA, 0).id();
        itens.adicionar(ordem, adicional.id(), estoqueId, 2, BigDecimal.ONE);
        ordens.enviarOrcamento(ordem);

        var detalhes = consulta.consultar(ordem).orElseThrow();
        var servicoAdicional = detalhes.servicos().stream().filter(s -> s.id().equals(adicional.id())).findFirst().orElseThrow();
        assertTrue(servicoAdicional.adicional());
        assertEquals("PENDENTE", servicoAdicional.situacaoOrcamentaria());
        assertEquals(2, servicoAdicional.itens().getFirst().quantidade());
        assertEquals(1, detalhes.pendencias().size());
        assertEquals(0, new BigDecimal("10").compareTo(detalhes.orcamento().valorAprovado()));
        assertEquals(0, new BigDecimal("12").compareTo(detalhes.orcamento().valorPendente()));
    }
}
