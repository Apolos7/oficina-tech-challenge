package br.com.fiap.oficina;

import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.port.out.UnidadeDeTrabalho;
import br.com.fiap.oficina.application.auditoria.ConsultarHistoricoAuditoria;
import br.com.fiap.oficina.application.auditoria.IdentificadorUsuarioAutenticado;
import br.com.fiap.oficina.application.auditoria.TipoRegistroAuditoria;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.domain.ItemDoServico;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.PedidoDeCompra;
import br.com.fiap.oficina.domain.PendenciaDeEstoque;
import br.com.fiap.oficina.domain.ServicoDaOS;
import br.com.fiap.oficina.domain.ValidacaoCpfCnpj;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class PersistenciaOrdemServicoEstoqueIT {
    @Autowired private RepositorioOrdensDeServico repositorioOrdens;
    @Autowired private RepositorioItensEstoque repositorioEstoque;
    @Autowired private UnidadeDeTrabalho unidadeDeTrabalho;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ConsultarHistoricoAuditoria historico;

    private record UsuarioTeste(String idUsuario) implements IdentificadorUsuarioAutenticado { }

    @Test
    void consultaHistoricoDaOrdemComResponsavelEAlteracaoDeStatus() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemComServico(dados);
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                new UsuarioTeste("auditor-os"), "", List.of(new SimpleGrantedAuthority("AUDITORIA_CONSULTAR"))));
        SecurityContextHolder.setContext(contexto);
        try {
            unidadeDeTrabalho.executar(() -> repositorioOrdens.salvar(ordem));
            ordem.iniciarDiagnostico();
            unidadeDeTrabalho.executar(() -> repositorioOrdens.salvar(ordem));
            var eventos = historico.consultar(TipoRegistroAuditoria.ORDEM_DE_SERVICO, ordem.id());
            assertEquals(2, eventos.size());
            assertEquals("auditor-os", eventos.get(1).usuarioId());
            assertEquals("RECEBIDA", eventos.get(1).alteracoes().get("status").anterior());
            assertEquals("EM_DIAGNOSTICO", eventos.get(1).alteracoes().get("status").atual());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void restauraVinculosDecisoesPendenciasEPedidosDeCompra() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = criarOrdem(dados);
        ServicoDaOSAdicional adicional = adicionarServicoAdicional(ordem, dados.servicoCatalogoId(), dados.itemEstoqueId());
        ItemEstoque estoque = ItemEstoque.restaurar(dados.itemEstoqueId(), "Filtro", ItemEstoque.Tipo.PECA, 2,
                List.of(new PendenciaDeEstoque(adicional.itemId(), 3)), List.of(PedidoDeCompra.restaurar(UUID.randomUUID(),
                        adicional.itemId(), 3, PedidoDeCompra.Status.AGUARDANDO_RECEBIMENTO)));
        ItemEstoque estoqueSemVinculos = ItemEstoque.restaurar(dados.itemEstoqueId(), "Filtro",
                ItemEstoque.Tipo.PECA, 2, List.of(), List.of());

        unidadeDeTrabalho.executar(() -> {
            repositorioEstoque.salvar(estoqueSemVinculos);
            repositorioOrdens.salvar(ordem);
            repositorioEstoque.salvar(estoque);
        });

        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM ordem_servico_AUD WHERE id = ?", Integer.class, ordem.id()));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM servico_os_AUD WHERE ordem_servico_id = ?", Integer.class, ordem.id()));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM item_do_servico_AUD WHERE id = ?", Integer.class, adicional.itemId()));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM item_estoque_AUD WHERE id = ?", Integer.class, dados.itemEstoqueId()));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM pendencia_estoque_AUD WHERE item_do_servico_id = ?", Integer.class, adicional.itemId()));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM pedido_compra_AUD WHERE item_do_servico_id = ?", Integer.class, adicional.itemId()));

        OrdemDeServico recuperada = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, recuperada.status());
        assertTrue(recuperada.decisaoInicialRegistrada());
        assertTrue(recuperada.rodadaAdicionalEmAvaliacao());
        assertEquals(2, recuperada.servicos().size());
        ServicoDaOS servicoAdicionalRecuperado = recuperada.servicos().stream()
                .filter(ServicoDaOS::adicional).findFirst().orElseThrow();
        assertTrue(servicoAdicionalRecuperado.adicional());
        assertEquals(ServicoDaOS.SituacaoOrcamentaria.PENDENTE,
                servicoAdicionalRecuperado.situacaoOrcamentaria());
        assertEquals(adicional.itemId(), servicoAdicionalRecuperado.itens().getFirst().id());
        assertEquals(dados.itemEstoqueId(), servicoAdicionalRecuperado.itens().getFirst().itemEstoqueId());

        ItemEstoque estoqueRecuperado = repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow();
        assertEquals(List.of(new PendenciaDeEstoque(adicional.itemId(), 3)), estoqueRecuperado.pendencias());
        assertEquals(1, estoqueRecuperado.pedidosDeCompra().size());
        assertEquals(adicional.itemId(), estoqueRecuperado.pedidosDeCompra().getFirst().itemDoServicoId());
        assertEquals(0, recuperada.orcamento().valorAprovado().compareTo(new BigDecimal("100")));
        assertEquals(0, recuperada.orcamento().valorPendente().compareTo(new BigDecimal("50")));
    }

    @Test
    void revertePersistenciaCoordenadaQuandoUmaDasGravacoesFalha() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = criarOrdem(dados);
        ItemEstoque estoque = ItemEstoque.restaurar(dados.itemEstoqueId(), "Filtro", ItemEstoque.Tipo.PECA, 0,
                List.of(), List.of());

        assertThrows(IllegalStateException.class, () -> unidadeDeTrabalho.executar(() -> {
            repositorioEstoque.salvar(estoque);
            repositorioOrdens.salvar(ordem);
            throw new IllegalStateException("Falha simulada");
        }));

        assertTrue(repositorioOrdens.buscarPorId(ordem.id()).isEmpty());
        assertTrue(repositorioEstoque.buscarPorId(dados.itemEstoqueId()).isEmpty());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM ordem_servico_AUD WHERE id = ?", Integer.class, ordem.id()));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM item_estoque_AUD WHERE id = ?", Integer.class, dados.itemEstoqueId()));
    }

    @Test
    void restauraDistintamenteFormasDeEncerramentoEEntrega() {
        Dados dadosReprovacao = prepararDados();
        OrdemDeServico reprovada = ordemComServico(dadosReprovacao);
        reprovada.iniciarDiagnostico();
        reprovada.gerarOrcamento();
        reprovada.reprovarOrcamento();
        reprovada.registrarEntrega(reprovada.id(), dadosReprovacao.cliente().id());

        Dados dadosAtendente = prepararDados();
        OrdemDeServico encerradaPeloAtendente = ordemComServico(dadosAtendente);
        encerradaPeloAtendente.iniciarDiagnostico();
        encerradaPeloAtendente.gerarOrcamento();
        encerradaPeloAtendente.finalizarPeloAtendente();

        Dados dadosConclusao = prepararDados();
        OrdemDeServico concluidaPeloMecanico = ordemComServico(dadosConclusao);
        var servico = concluidaPeloMecanico.servicos().getFirst();
        concluidaPeloMecanico.iniciarDiagnostico();
        concluidaPeloMecanico.gerarOrcamento();
        concluidaPeloMecanico.aprovarOrcamento();
        concluidaPeloMecanico.iniciarExecucao();
        concluidaPeloMecanico.iniciarExecucaoServico(servico.id());
        concluidaPeloMecanico.concluirServico(servico.id());
        concluidaPeloMecanico.finalizarExecucao();

        unidadeDeTrabalho.executar(() -> {
            repositorioOrdens.salvar(reprovada);
            repositorioOrdens.salvar(encerradaPeloAtendente);
            repositorioOrdens.salvar(concluidaPeloMecanico);
        });

        OrdemDeServico recuperadaReprovada = repositorioOrdens.buscarPorId(reprovada.id()).orElseThrow();
        assertEquals(OrdemDeServico.FormaEncerramento.REPROVACAO_ORCAMENTO_INICIAL,
                recuperadaReprovada.formaEncerramento());
        assertEquals(OrdemDeServico.Status.ENTREGUE, recuperadaReprovada.status());
        assertEquals(OrdemDeServico.FormaEncerramento.ENCERRAMENTO_ATENDENTE,
                repositorioOrdens.buscarPorId(encerradaPeloAtendente.id()).orElseThrow().formaEncerramento());
        assertEquals(OrdemDeServico.FormaEncerramento.CONCLUSAO_SERVICOS,
                repositorioOrdens.buscarPorId(concluidaPeloMecanico.id()).orElseThrow().formaEncerramento());
    }

    @Test
    void impedeVinculosParaReferenciasInexistentes() {
        int quantidadeAnterior = jdbc.queryForObject("SELECT count(*) FROM ordem_servico", Integer.class);
        assertThrows(RuntimeException.class, () -> jdbc.update("INSERT INTO ordem_servico (id, cliente_id, veiculo_id, "
                        + "status, orcamento_enviado, decisao_inicial_registrada, rodada_adicional_em_avaliacao) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                OrdemDeServico.Status.RECEBIDA.name(), false, false, false));
        assertEquals(quantidadeAnterior, jdbc.queryForObject("SELECT count(*) FROM ordem_servico", Integer.class));
    }

    @Test
    void impedeAssociarPendenciaOuPedidoAoEstoqueDiferenteDoItemDoServico() {
        Dados dados = prepararDados();
        UUID outroItemEstoqueId = UUID.randomUUID();
        OrdemDeServico ordem = ordemComServico(dados);
        ordem.iniciarDiagnostico();
        var servico = ordem.servicos().getFirst();
        ItemDoServico item = ordem.adicionarItem(servico.id(), dados.itemEstoqueId(), 1, BigDecimal.ONE);
        ItemEstoque estoque = ItemEstoque.restaurar(dados.itemEstoqueId(), "Filtro", ItemEstoque.Tipo.PECA, 0,
                List.of(), List.of());
        ItemEstoque outroEstoque = ItemEstoque.restaurar(outroItemEstoqueId, "Óleo", ItemEstoque.Tipo.INSUMO, 0,
                List.of(), List.of());
        unidadeDeTrabalho.executar(() -> {
            repositorioEstoque.salvar(estoque);
            repositorioEstoque.salvar(outroEstoque);
            repositorioOrdens.salvar(ordem);
        });

        assertThrows(RuntimeException.class, () -> jdbc.update("INSERT INTO pendencia_estoque "
                        + "(item_estoque_id, item_do_servico_id, quantidade) VALUES (?, ?, ?)",
                outroItemEstoqueId, item.id(), 1));
        assertThrows(RuntimeException.class, () -> jdbc.update("INSERT INTO pedido_compra "
                        + "(id, item_estoque_id, item_do_servico_id, quantidade, status) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), outroItemEstoqueId, item.id(), 1,
                PedidoDeCompra.Status.AGUARDANDO_RECEBIMENTO.name()));
    }

    private Dados prepararDados() {
        UUID clienteId = UUID.randomUUID();
        UUID veiculoId = UUID.randomUUID();
        UUID servicoId = UUID.randomUUID();
        UUID itemEstoqueId = UUID.randomUUID();
        String documento = documentoValido();
        String placa = "ABC" + String.format("%04d", Math.floorMod(UUID.randomUUID().hashCode(), 10_000));
        jdbc.update("INSERT INTO cliente (id, nome, documento, email) VALUES (?, ?, ?, ?)", clienteId,
                "Joana", documento, "joana-" + clienteId + "@example.com");
        jdbc.update("INSERT INTO veiculo (id, cliente_id, placa, marca, modelo, ano) VALUES (?, ?, ?, ?, ?, ?)",
                veiculoId, clienteId, placa, "Fiat", "Uno", 2020);
        jdbc.update("INSERT INTO servico (id, descricao, preco) VALUES (?, ?, ?)", servicoId, "Reparo", 100);
        return new Dados(Cliente.reconstituir(clienteId, "Joana", documento,
                "joana-" + clienteId + "@example.com", null,
                List.of(new Cliente.DadosVeiculo(veiculoId, placa, "Fiat", "Uno", 2020))),
                servicoId, itemEstoqueId);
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

    private OrdemDeServico criarOrdem(Dados dados) {
        OrdemDeServico ordem = ordemComServico(dados);
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();
        ordem.iniciarExecucao();
        return ordem;
    }

    private OrdemDeServico ordemComServico(Dados dados) {
        OrdemDeServico ordem = OrdemDeServico.receber(dados.cliente(), dados.cliente().veiculos().getFirst().id());
        ordem.adicionarServico(dados.servicoCatalogoId(), "Reparo", new BigDecimal("100"));
        return ordem;
    }

    private ServicoDaOSAdicional adicionarServicoAdicional(OrdemDeServico ordem, UUID catalogoId, UUID itemEstoqueId) {
        ordem.iniciarDiagnosticoAdicional();
        var servico = ordem.adicionarServicoAdicional(catalogoId, "Reparo adicional", new BigDecimal("20"));
        ItemDoServico item = ordem.adicionarItem(servico.id(), itemEstoqueId, 3, new BigDecimal("10"));
        ordem.gerarOrcamento();
        return new ServicoDaOSAdicional(item.id());
    }

    private record Dados(Cliente cliente, UUID servicoCatalogoId, UUID itemEstoqueId) { }
    private record ServicoDaOSAdicional(UUID itemId) { }
}
