package br.com.fiap.oficina;

import java.time.Instant;
import java.time.Clock;
import java.time.ZoneOffset;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioPriorizacao;
import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import br.com.fiap.oficina.application.ordemservico.DadosPendenciaEstoque;
import br.com.fiap.oficina.application.ordemservico.DadosOrcamentoDaOS;
import br.com.fiap.oficina.application.ordemservico.ReferenciaItemDoServico;
import br.com.fiap.oficina.application.ordemservico.ReferenciaPedidoDeCompra;
import br.com.fiap.oficina.application.port.in.ConsultaOrcamentoDaOS;
import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import br.com.fiap.oficina.application.port.in.GestaoPedidosDeCompra;
import br.com.fiap.oficina.application.ordemservico.CoordenacaoEstoqueDaOrdemDeServico;
import br.com.fiap.oficina.application.ordemservico.GestaoOrdensDeServicoCoordenacao;
import br.com.fiap.oficina.application.ordemservico.PublicacaoDeNotificacoesDaOrdem;
import br.com.fiap.oficina.application.ordemservico.GestaoPedidosDeCompraCoordenacao;
import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.domain.ItemDoServico;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.PedidoDeCompra;
import br.com.fiap.oficina.domain.PendenciaDeEstoque;
import br.com.fiap.oficina.domain.ResultadoDoCancelamentoDoItemDoServico;
import br.com.fiap.oficina.domain.ServicoDaOS;
import br.com.fiap.oficina.domain.ValidacaoCpfCnpj;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Import(PersistenciaOrdemServicoEstoqueIT.RelogioDeTeste.class)
class PersistenciaOrdemServicoEstoqueIT {
    private static final AtomicInteger SEQUENCIA_PLACAS = new AtomicInteger();
    @Autowired private RepositorioOrdensDeServico repositorioOrdens;
    @Autowired private RepositorioItensEstoque repositorioEstoque;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private GestaoItensDaOrdemDeServico gestaoItens;
    @Autowired private GestaoPedidosDeCompra gestaoPedidos;
    @Autowired private GestaoOrdensDeServico gestaoOrdens;
    @Autowired private PublicacaoDeNotificacoesDaOrdem notificacoes;
    @Autowired private ConsultaOrcamentoDaOS consultaOrcamento;
    @Autowired private JdbcTemplate jdbc;

    @TestConfiguration(proxyBeanMethods = false)
    static class RelogioDeTeste {
        @Bean
        @Primary
        Clock relogioDeTeste() {
            return Clock.fixed(Instant.parse("2026-12-25T00:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Test
    void executaCicloPrincipalDaOsPelosCasosDeUsoDaAplicacao() {
        Dados dados = prepararDados();
        UUID veiculoId = dados.cliente().veiculos().getFirst().id();

        UUID ordemId = gestaoOrdens.receber(dados.cliente().id(), veiculoId, List.of(dados.servicoCatalogoId()));
        gestaoOrdens.iniciarDiagnostico(ordemId);
        DadosOrcamentoDaOS orcamento = gestaoOrdens.enviarOrcamento(ordemId);
        assertEquals(0, new BigDecimal("100.00").compareTo(orcamento.valorPendente()));
        gestaoOrdens.aprovarOrcamento(ordemId);
        gestaoOrdens.iniciarExecucao(ordemId);
        OrdemDeServico ordem = repositorioOrdens.buscarPorId(ordemId).orElseThrow();
        UUID servicoDaOsId = ordem.servicos().getFirst().id();
        gestaoOrdens.iniciarExecucaoServico(ordemId, servicoDaOsId);
        gestaoOrdens.concluirServico(ordemId, servicoDaOsId);
        gestaoOrdens.finalizarExecucao(ordemId);
        gestaoOrdens.registrarEntrega(ordemId, ordemId, dados.cliente().id());

        assertEquals(OrdemDeServico.Status.ENTREGUE,
                repositorioOrdens.buscarPorId(ordemId).orElseThrow().status());
    }

    @Test
    void consomeItensReservadosDeVariosServicosSemDescontarEstoqueNovamente() {
        Dados dados = prepararDados();
        UUID segundoServicoId = UUID.randomUUID();
        jdbc.update("INSERT INTO servico (id, descricao, preco) VALUES (?, ?, ?)", segundoServicoId, "Alinhamento", 80);
        UUID ordemId = gestaoOrdens.receber(dados.cliente().id(), dados.cliente().veiculos().getFirst().id(),
                List.of(dados.servicoCatalogoId(), segundoServicoId));
        OrdemDeServico ordem = repositorioOrdens.buscarPorId(ordemId).orElseThrow();
        ItemEstoque estoque = ItemEstoque.restaurar(dados.itemEstoqueId(), "Filtro", ItemEstoque.Tipo.PECA,
                4, List.of(), List.of());
        executarEmTransacao(() -> repositorioEstoque.salvar(estoque));

        gestaoOrdens.iniciarDiagnostico(ordemId);
        var primeiro = ordem.servicos().getFirst();
        var segundo = ordem.servicos().getLast();
        var itemUm = gestaoItens.adicionar(ordemId, primeiro.id(), dados.itemEstoqueId(), 1, BigDecimal.ONE);
        var itemDois = gestaoItens.adicionar(ordemId, primeiro.id(), dados.itemEstoqueId(), 1, BigDecimal.ONE);
        var itemTres = gestaoItens.adicionar(ordemId, segundo.id(), dados.itemEstoqueId(), 2, BigDecimal.ONE);
        gestaoOrdens.enviarOrcamento(ordemId);
        gestaoOrdens.aprovarOrcamento(ordemId);
        gestaoOrdens.iniciarExecucao(ordemId);
        gestaoOrdens.iniciarExecucaoServico(ordemId, primeiro.id());
        gestaoOrdens.iniciarExecucaoServico(ordemId, segundo.id());

        gestaoOrdens.registrarConsumoItem(ordemId, primeiro.id(), itemUm.id());
        gestaoOrdens.registrarConsumoItem(ordemId, primeiro.id(), itemDois.id());
        gestaoOrdens.registrarConsumoItem(ordemId, segundo.id(), itemTres.id());
        gestaoOrdens.concluirServico(ordemId, primeiro.id());
        gestaoOrdens.concluirServico(ordemId, segundo.id());

        OrdemDeServico atualizada = repositorioOrdens.buscarPorId(ordemId).orElseThrow();
        assertTrue(atualizada.servicos().stream().flatMap(servico -> servico.itens().stream())
                .allMatch(item -> item.status() == ItemDoServico.Status.UTILIZADO));
        assertEquals(0, repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow().quantidadeDisponivel());
        assertThrows(IllegalStateException.class,
                () -> gestaoOrdens.registrarConsumoItem(ordemId, primeiro.id(), itemUm.id()));
    }

    @Test
    void inicioEConsumoRejeitamServicoPendenteOuItemDeEstoquePendente() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemEmDiagnostico(dados, 0);
        UUID servicoId = ordem.servicos().getFirst().id();
        var item = gestaoItens.adicionar(ordem.id(), servicoId, dados.itemEstoqueId(), 1, BigDecimal.ONE);
        gestaoOrdens.enviarOrcamento(ordem.id());

        assertThrows(IllegalStateException.class, () -> gestaoOrdens.iniciarExecucao(ordem.id()));
        gestaoOrdens.aprovarOrcamento(ordem.id());
        gestaoOrdens.iniciarExecucao(ordem.id());
        assertThrows(IllegalStateException.class,
                () -> gestaoOrdens.iniciarExecucaoServico(ordem.id(), servicoId));
        assertThrows(IllegalStateException.class,
                () -> gestaoOrdens.concluirServico(ordem.id(), servicoId));
        assertThrows(IllegalStateException.class,
                () -> gestaoOrdens.registrarConsumoItem(ordem.id(), servicoId, item.id()));

        OrdemDeServico semAlteracoes = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, semAlteracoes.status());
        assertEquals(ServicoDaOS.SituacaoExecucao.NAO_INICIADO, semAlteracoes.servicos().getFirst().situacaoExecucao());
        assertEquals(ItemDoServico.Status.PENDENTE, semAlteracoes.servicos().getFirst().itens().getFirst().status());
    }

    @Test
    void falhaAoSalvarEstoqueReverteConsumoJaPersistidoNaOs() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemEmDiagnostico(dados, 1);
        UUID servicoId = ordem.servicos().getFirst().id();
        var item = gestaoItens.adicionar(ordem.id(), servicoId, dados.itemEstoqueId(), 1, BigDecimal.ONE);
        gestaoOrdens.enviarOrcamento(ordem.id());
        gestaoOrdens.aprovarOrcamento(ordem.id());
        gestaoOrdens.iniciarExecucao(ordem.id());
        gestaoOrdens.iniciarExecucaoServico(ordem.id(), servicoId);
        RepositorioItensEstoque estoqueComFalha = new RepositorioItensEstoque() {
            @Override public Optional<ItemEstoque> buscarPorId(UUID id) {
                return repositorioEstoque.buscarPorId(id);
            }
            @Override public Optional<ItemEstoque> buscarParaAtualizacao(UUID id) {
                return repositorioEstoque.buscarParaAtualizacao(id);
            }
            @Override public List<ItemEstoque> listar() { return repositorioEstoque.listar(); }
            @Override public Optional<ReferenciaPedidoDeCompra> buscarReferenciaDoPedido(UUID pedidoId) {
                return repositorioEstoque.buscarReferenciaDoPedido(pedidoId);
            }
            @Override public void salvar(ItemEstoque itemEstoque) {
                throw new IllegalStateException("Falha simulada ao salvar estoque");
            }
            @Override public boolean excluir(UUID id) { return repositorioEstoque.excluir(id); }
        };
        GestaoOrdensDeServicoCoordenacao coordenacao = new GestaoOrdensDeServicoCoordenacao(repositorioOrdens,
                Mockito.mock(RepositorioClientes.class), Mockito.mock(RepositorioServicos.class),
                estoqueComFalha, gestaoItens, notificacoes, Clock.systemUTC(), Mockito.mock(RepositorioPriorizacao.class));

        assertThrows(IllegalStateException.class, () -> executarEmTransacao(
                () -> coordenacao.registrarConsumoItem(ordem.id(), servicoId, item.id())));

        assertEquals(ItemDoServico.Status.RESERVADO, repositorioOrdens.buscarPorId(ordem.id()).orElseThrow()
                .servicos().getFirst().itens().getFirst().status());
        assertEquals(0, repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow().quantidadeDisponivel());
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

        executarEmTransacao(() -> {
            repositorioEstoque.salvar(estoqueSemVinculos);
            repositorioOrdens.salvar(ordem);
            repositorioEstoque.salvar(estoque);
        });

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

        assertThrows(IllegalStateException.class, () -> executarEmTransacao(() -> {
            repositorioEstoque.salvar(estoque);
            repositorioOrdens.salvar(ordem);
            throw new IllegalStateException("Falha simulada");
        }));

        assertTrue(repositorioOrdens.buscarPorId(ordem.id()).isEmpty());
        assertTrue(repositorioEstoque.buscarPorId(dados.itemEstoqueId()).isEmpty());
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
        concluidaPeloMecanico.iniciarExecucaoServico(servico.id(), Instant.now());
        concluidaPeloMecanico.concluirServico(servico.id(), Instant.now());
        concluidaPeloMecanico.finalizarExecucao();

        executarEmTransacao(() -> {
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
        executarEmTransacao(() -> {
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

    @Test
    void reservaSaldoOuRegistraPendenciaEPermiteLiberacaoAoCancelar() {
        Dados dados = prepararDados();
        OrdemDeServico primeira = ordemEmDiagnostico(dados, 1);
        OrdemDeServico segunda = ordemEmDiagnostico(dados, 1);

        var reservado = gestaoItens.adicionar(primeira.id(), primeira.servicos().getFirst().id(),
                dados.itemEstoqueId(), 1, BigDecimal.TEN);
        var pendente = gestaoItens.adicionar(segunda.id(), segunda.servicos().getFirst().id(),
                dados.itemEstoqueId(), 1, BigDecimal.TEN);

        assertEquals(ItemDoServico.Status.RESERVADO, reservado.status());
        assertEquals(ItemDoServico.Status.PENDENTE, pendente.status());
        assertEquals(0, repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow().quantidadeDisponivel());
        assertEquals(List.of(new PendenciaDeEstoque(pendente.id(), 1)),
                repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow().pendencias());

        gestaoItens.cancelar(primeira.id(), primeira.servicos().getFirst().id(), reservado.id());
        gestaoItens.cancelar(segunda.id(), segunda.servicos().getFirst().id(), pendente.id());

        ItemEstoque estoque = repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow();
        assertEquals(1, estoque.quantidadeDisponivel());
        assertTrue(estoque.pendencias().isEmpty());
        assertEquals(ItemDoServico.Status.CANCELADO, repositorioOrdens.buscarPorId(primeira.id()).orElseThrow()
                .servicos().getFirst().itens().getFirst().status());
    }

    @Test
    void serializaOrdensConcorrentesParaNaoReservarMaisQueOSaldoDisponivel() throws Exception {
        Dados dados = prepararDados();
        OrdemDeServico primeira = ordemEmDiagnostico(dados, 1);
        OrdemDeServico segunda = ordemEmDiagnostico(dados, 1);
        CountDownLatch prontas = new CountDownLatch(2);
        CountDownLatch inicio = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var uma = executor.submit(() -> {
                prontas.countDown();
                if (!inicio.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
                return gestaoItens.adicionar(primeira.id(), primeira.servicos().getFirst().id(),
                        dados.itemEstoqueId(), 1, BigDecimal.ONE);
            });
            var outra = executor.submit(() -> {
                prontas.countDown();
                if (!inicio.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
                return gestaoItens.adicionar(segunda.id(), segunda.servicos().getFirst().id(),
                        dados.itemEstoqueId(), 1, BigDecimal.ONE);
            });
            assertTrue(prontas.await(10, TimeUnit.SECONDS));
            inicio.countDown();
            List<ItemDoServico.Status> status = List.of(uma.get(10, TimeUnit.SECONDS).status(),
                    outra.get(10, TimeUnit.SECONDS).status());
            assertEquals(1, status.stream().filter(s -> s == ItemDoServico.Status.RESERVADO).count());
            assertEquals(1, status.stream().filter(s -> s == ItemDoServico.Status.PENDENTE).count());
        }
        assertEquals(0, repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow().quantidadeDisponivel());
    }

    @Test
    void rollbackEvitaAlteracaoParcialQuandoGravacaoDaOsFalha() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemEmDiagnostico(dados, 1);
        GestaoItensDaOrdemDeServico coordenacaoComFalha = new CoordenacaoEstoqueDaOrdemDeServico(
                new RepositorioOrdensDeServico() {
                    @Override public Optional<OrdemDeServico> buscarPorId(UUID id) {
                        return repositorioOrdens.buscarPorId(id);
                    }
                    @Override public Optional<OrdemDeServico> buscarParaAtualizacao(UUID id) {
                        return repositorioOrdens.buscarParaAtualizacao(id);
                    }
                    @Override public Optional<ReferenciaItemDoServico>
                    buscarReferenciaDoItem(UUID itemDoServicoId) {
                        return repositorioOrdens.buscarReferenciaDoItem(itemDoServicoId);
                    }
                    @Override public void salvar(OrdemDeServico ordemAtualizada) {
                        throw new IllegalStateException("Falha simulada na gravação da OS");
                    }
                }, repositorioEstoque, notificacoes);

        assertThrows(IllegalStateException.class, () -> executarEmTransacao(() -> coordenacaoComFalha.adicionar(
                ordem.id(), ordem.servicos().getFirst().id(), dados.itemEstoqueId(), 1, BigDecimal.ONE)));
        assertEquals(1, repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow().quantidadeDisponivel());
        assertTrue(repositorioOrdens.buscarPorId(ordem.id()).orElseThrow().servicos().getFirst().itens().isEmpty());
    }

    @Test
    void rejeicoesELiberacaoDoAtendenteAtualizamEstoqueComAOrdem() {
        Dados dados = prepararDados();
        OrdemDeServico reprovada = ordemEmDiagnostico(dados, 1);
        UUID servicoReprovado = reprovada.servicos().getFirst().id();
        gestaoItens.adicionar(reprovada.id(), servicoReprovado, dados.itemEstoqueId(), 1, BigDecimal.ONE);
        gestaoItens.adicionar(reprovada.id(), servicoReprovado, dados.itemEstoqueId(), 2, BigDecimal.ONE);
        OrdemDeServico reprovadaAguardando = repositorioOrdens.buscarPorId(reprovada.id()).orElseThrow();
        reprovadaAguardando.gerarOrcamento();
        executarEmTransacao(() -> repositorioOrdens.salvar(reprovadaAguardando));
        gestaoItens.reprovarOrcamento(reprovadaAguardando.id());
        assertEquals(1, repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow().quantidadeDisponivel());
        assertTrue(repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow().pendencias().isEmpty());

        Dados dadosAtendente = prepararDados();
        OrdemDeServico encerrada = ordemEmDiagnostico(dadosAtendente, 1);
        gestaoItens.adicionar(encerrada.id(), encerrada.servicos().getFirst().id(),
                dadosAtendente.itemEstoqueId(), 1, BigDecimal.ONE);
        OrdemDeServico encerradaAguardando = repositorioOrdens.buscarPorId(encerrada.id()).orElseThrow();
        encerradaAguardando.gerarOrcamento();
        executarEmTransacao(() -> repositorioOrdens.salvar(encerradaAguardando));
        gestaoItens.finalizarPeloAtendente(encerradaAguardando.id());
        assertEquals(1, repositorioEstoque.buscarPorId(dadosAtendente.itemEstoqueId()).orElseThrow().quantidadeDisponivel());
        assertEquals(ItemDoServico.Status.CANCELADO, repositorioOrdens.buscarPorId(encerradaAguardando.id()).orElseThrow()
                .servicos().getFirst().itens().getFirst().status());
    }

    @Test
    void recusaDeServicoAdicionalLiberaSomenteOsItensDaqueleServico() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemEmDiagnostico(dados, 2);
        UUID servicoInicialId = ordem.servicos().getFirst().id();
        gestaoItens.adicionar(ordem.id(), servicoInicialId, dados.itemEstoqueId(), 1, BigDecimal.ONE);
        OrdemDeServico ordemComComposicaoInicial = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        ordemComComposicaoInicial.gerarOrcamento();
        ordemComComposicaoInicial.aprovarOrcamento();
        ordemComComposicaoInicial.iniciarExecucao();
        executarEmTransacao(() -> repositorioOrdens.salvar(ordemComComposicaoInicial));

        OrdemDeServico ordemEmExecucao = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        ordemEmExecucao.iniciarDiagnosticoAdicional();
        var adicional = ordemEmExecucao.adicionarServicoAdicional(dados.servicoCatalogoId(), "Reparo adicional", BigDecimal.TEN);
        executarEmTransacao(() -> repositorioOrdens.salvar(ordemEmExecucao));
        var itemAdicional = gestaoItens.adicionar(ordem.id(), adicional.id(), dados.itemEstoqueId(), 1, BigDecimal.ONE);
        OrdemDeServico aguardando = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        aguardando.gerarOrcamento();
        executarEmTransacao(() -> repositorioOrdens.salvar(aguardando));

        gestaoItens.recusarServicoAdicional(ordem.id(), adicional.id());

        OrdemDeServico recuperada = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, recuperada.status());
        assertEquals(ItemDoServico.Status.CANCELADO, recuperada.servicos().stream()
                .filter(ServicoDaOS::adicional).findFirst().orElseThrow().itens().getFirst().status());
        assertEquals(ItemDoServico.Status.RESERVADO, recuperada.servicos().stream()
                .filter(servico -> !servico.adicional()).findFirst().orElseThrow().itens().getFirst().status());
        assertEquals(1, repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow().quantidadeDisponivel());
        assertEquals(itemAdicional.id(), recuperada.servicos().stream().filter(ServicoDaOS::adicional)
                .findFirst().orElseThrow().itens().getFirst().id());
    }

    @Test
    void geraPedidoIntegralSomenteDepoisDeAprovadoERecebeReservandoNaOs() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemEmDiagnostico(dados, 0);
        var item = gestaoItens.adicionar(ordem.id(), ordem.servicos().getFirst().id(),
                dados.itemEstoqueId(), 3, BigDecimal.ONE);
        assertEquals(List.of(new DadosPendenciaEstoque(item.id(), 3)),
                gestaoPedidos.consultarPendencias(dados.itemEstoqueId()));
        assertThrows(IllegalStateException.class, () -> gestaoPedidos.gerar(item.id()));

        OrdemDeServico aprovada = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        aprovada.gerarOrcamento();
        aprovada.aprovarOrcamento();
        executarEmTransacao(() -> repositorioOrdens.salvar(aprovada));
        var pedido = gestaoPedidos.gerar(item.id());
        assertEquals(3, pedido.quantidade());
        assertEquals(item.id(), pedido.itemDoServicoId());

        gestaoPedidos.registrarRecebimento(pedido.id());

        ItemEstoque estoque = repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow();
        OrdemDeServico atualizada = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        assertTrue(estoque.pendencias().isEmpty());
        assertEquals(0, estoque.quantidadeDisponivel());
        assertEquals(PedidoDeCompra.Status.RECEBIDO, estoque.pedidosDeCompra().getFirst().status());
        assertEquals(ItemDoServico.Status.RESERVADO, atualizada.servicos().getFirst().itens().getFirst().status());

        UUID servicoDaOsId = atualizada.servicos().getFirst().id();
        gestaoOrdens.iniciarExecucao(ordem.id());
        gestaoOrdens.iniciarExecucaoServico(ordem.id(), servicoDaOsId);

        OrdemDeServico emExecucao = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, emExecucao.status());
        assertEquals(ServicoDaOS.SituacaoExecucao.EM_EXECUCAO,
                emExecucao.servicos().getFirst().situacaoExecucao());
    }

    @Test
    void adicionalPendenteNaoPodeGerarPedidoMesmoComOrcamentoInicialAprovado() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemEmDiagnostico(dados, 0);
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();
        ordem.iniciarExecucao();
        ordem.iniciarDiagnosticoAdicional();
        var adicional = ordem.adicionarServicoAdicional(dados.servicoCatalogoId(), "Descoberta", BigDecimal.TEN);
        executarEmTransacao(() -> repositorioOrdens.salvar(ordem));
        var item = gestaoItens.adicionar(ordem.id(), adicional.id(), dados.itemEstoqueId(), 2, BigDecimal.ONE);
        OrdemDeServico aguardando = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        aguardando.gerarOrcamento();
        executarEmTransacao(() -> repositorioOrdens.salvar(aguardando));

        assertThrows(IllegalStateException.class, () -> gestaoPedidos.gerar(item.id()));
        assertTrue(repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow().pedidosDeCompra().isEmpty());
    }

    @Test
    void rollbackDoRecebimentoMantemPedidoPendenciaEItemSemReservaParcial() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemEmDiagnostico(dados, 0);
        var item = gestaoItens.adicionar(ordem.id(), ordem.servicos().getFirst().id(),
                dados.itemEstoqueId(), 2, BigDecimal.ONE);
        OrdemDeServico aprovada = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        aprovada.gerarOrcamento();
        aprovada.aprovarOrcamento();
        executarEmTransacao(() -> repositorioOrdens.salvar(aprovada));
        var pedido = gestaoPedidos.gerar(item.id());
        GestaoPedidosDeCompra coordenacaoComFalha = new GestaoPedidosDeCompraCoordenacao(repositorioOrdens,
                new RepositorioItensEstoque() {
                    @Override public Optional<ItemEstoque> buscarPorId(UUID id) {
                        return repositorioEstoque.buscarPorId(id);
                    }
                    @Override public Optional<ItemEstoque> buscarParaAtualizacao(UUID id) {
                        return repositorioEstoque.buscarParaAtualizacao(id);
                    }
                    @Override public List<ItemEstoque> listar() { return repositorioEstoque.listar(); }
                    @Override public Optional<ReferenciaPedidoDeCompra>
                    buscarReferenciaDoPedido(UUID pedidoId) {
                        return repositorioEstoque.buscarReferenciaDoPedido(pedidoId);
                    }
                    @Override public void salvar(ItemEstoque itemEstoque) {
                        throw new IllegalStateException("Falha simulada ao salvar recebimento");
                    }
                    @Override public boolean excluir(UUID id) { return repositorioEstoque.excluir(id); }
                });

        assertThrows(IllegalStateException.class, () -> executarEmTransacao(
                () -> coordenacaoComFalha.registrarRecebimento(pedido.id())));
        assertEquals(ItemDoServico.Status.PENDENTE, repositorioOrdens.buscarPorId(ordem.id()).orElseThrow()
                .servicos().getFirst().itens().getFirst().status());
        ItemEstoque estoque = repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow();
        assertEquals(List.of(new PendenciaDeEstoque(item.id(), 2)), estoque.pendencias());
        assertEquals(PedidoDeCompra.Status.AGUARDANDO_RECEBIMENTO, estoque.pedidosDeCompra().getFirst().status());
    }

    @Test
    void consultaTotaisAprovadosPendentesEIgnoraServicosRecusados() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemEmDiagnostico(dados, 1);
        UUID servicoInicialId = ordem.servicos().getFirst().id();
        var itemInicial = gestaoItens.adicionar(ordem.id(), servicoInicialId, dados.itemEstoqueId(), 1,
                new BigDecimal("10"));
        assertEquals(0, consultaOrcamento.consultar(ordem.id()).orElseThrow().valorPendente()
                .compareTo(new BigDecimal("110")));

        OrdemDeServico composicaoInicial = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        composicaoInicial.gerarOrcamento();
        composicaoInicial.aprovarOrcamento();
        composicaoInicial.iniciarExecucao();
        executarEmTransacao(() -> repositorioOrdens.salvar(composicaoInicial));
        var aprovado = consultaOrcamento.consultar(ordem.id()).orElseThrow();
        assertEquals(0, aprovado.valorAprovado().compareTo(new BigDecimal("110")));
        assertEquals(0, aprovado.valorPendente().compareTo(BigDecimal.ZERO));

        OrdemDeServico emExecucao = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        emExecucao.iniciarDiagnosticoAdicional();
        var servicoAdicional = emExecucao.adicionarServicoAdicional(dados.servicoCatalogoId(),
                "Serviço descoberto", new BigDecimal("20"));
        executarEmTransacao(() -> repositorioOrdens.salvar(emExecucao));
        var itemAdicional = gestaoItens.adicionar(ordem.id(), servicoAdicional.id(), dados.itemEstoqueId(), 2,
                new BigDecimal("10"));
        OrdemDeServico rodadaAdicional = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        rodadaAdicional.gerarOrcamento();
        executarEmTransacao(() -> repositorioOrdens.salvar(rodadaAdicional));
        var aguardandoDecisao = consultaOrcamento.consultar(ordem.id()).orElseThrow();
        assertEquals(0, aguardandoDecisao.valorAprovado().compareTo(new BigDecimal("110")));
        assertEquals(0, aguardandoDecisao.valorPendente().compareTo(new BigDecimal("40")));

        jdbc.update("UPDATE servico SET preco = ? WHERE id = ?", new BigDecimal("999"), dados.servicoCatalogoId());
        OrdemDeServico comCatalogoAlterado = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        ServicoDaOS servicoInicialRecuperado = comCatalogoAlterado.servicos().stream()
                .filter(servico -> servico.id().equals(servicoInicialId)).findFirst().orElseThrow();
        assertEquals(dados.servicoCatalogoId(), servicoInicialRecuperado.servicoId());
        assertEquals(0, servicoInicialRecuperado.precoAplicado().compareTo(new BigDecimal("100")));

        gestaoItens.recusarServicoAdicional(ordem.id(), servicoAdicional.id());
        var depoisDaRecusa = consultaOrcamento.consultar(ordem.id()).orElseThrow();
        assertEquals(0, depoisDaRecusa.valorAprovado().compareTo(new BigDecimal("110")));
        assertEquals(0, depoisDaRecusa.valorPendente().compareTo(BigDecimal.ZERO));
        assertEquals(ItemDoServico.Status.CANCELADO, repositorioOrdens.buscarPorId(ordem.id()).orElseThrow()
                .servicos().stream().filter(ServicoDaOS::adicional).findFirst().orElseThrow().itens().getFirst().status());
        assertEquals(itemAdicional.id(), repositorioOrdens.buscarPorId(ordem.id()).orElseThrow()
                .servicos().stream().filter(ServicoDaOS::adicional).findFirst().orElseThrow().itens().getFirst().id());
        assertEquals(ItemDoServico.Status.RESERVADO, repositorioOrdens.buscarPorId(ordem.id()).orElseThrow()
                .servicos().stream().filter(servico -> servico.id().equals(servicoInicialId)).findFirst().orElseThrow()
                .itens().getFirst().status());
        assertEquals(dados.itemEstoqueId(), itemInicial.itemEstoqueId());
    }

    @Test
    void impedeDiagnosticoEOrcamentoSemServicoDaOs() {
        Dados dados = prepararDados();
        OrdemDeServico semServicos = OrdemDeServico.receber(dados.cliente(), dados.cliente().veiculos().getFirst().id());
        executarEmTransacao(() -> repositorioOrdens.salvar(semServicos));

        OrdemDeServico recuperada = repositorioOrdens.buscarPorId(semServicos.id()).orElseThrow();
        assertThrows(IllegalStateException.class, recuperada::iniciarDiagnostico);
        assertThrows(IllegalStateException.class, recuperada::gerarOrcamento);
        assertEquals(OrdemDeServico.Status.RECEBIDA, recuperada.status());
    }

    @Test
    void decisaoIndividualMantemRodadaAbertaAteTodosAdicionaisSeremDecididos() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemComServico(dados);
        ordem.iniciarDiagnostico();
        ordem.gerarOrcamento();
        ordem.aprovarOrcamento();
        ordem.iniciarExecucao();
        ordem.iniciarDiagnosticoAdicional();
        var primeiro = ordem.adicionarServicoAdicional(dados.servicoCatalogoId(), "Ajuste", new BigDecimal("10"));
        var segundo = ordem.adicionarServicoAdicional(dados.servicoCatalogoId(), "Correção", new BigDecimal("20"));
        executarEmTransacao(() -> repositorioOrdens.salvar(ordem));
        OrdemDeServico enviada = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        enviada.gerarOrcamento();
        executarEmTransacao(() -> repositorioOrdens.salvar(enviada));

        OrdemDeServico aguardando = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        aguardando.aprovarServicoAdicional(primeiro.id());
        executarEmTransacao(() -> repositorioOrdens.salvar(aguardando));
        var parcial = consultaOrcamento.consultar(ordem.id()).orElseThrow();
        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, parcial.status());
        assertEquals(0, parcial.valorAprovado().compareTo(new BigDecimal("110")));
        assertEquals(0, parcial.valorPendente().compareTo(new BigDecimal("20")));

        OrdemDeServico aposRecusa = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        aposRecusa.recusarServicoAdicional(segundo.id());
        executarEmTransacao(() -> repositorioOrdens.salvar(aposRecusa));
        var finalizada = consultaOrcamento.consultar(ordem.id()).orElseThrow();
        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, finalizada.status());
        assertEquals(0, finalizada.valorAprovado().compareTo(new BigDecimal("110")));
        assertEquals(0, finalizada.valorPendente().compareTo(BigDecimal.ZERO));
    }

    @Test
    void impedeAlteracaoDuranteAvaliacaoEFinalizacaoAposDecisaoDoCliente() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemEmDiagnostico(dados, 1);
        UUID servicoId = ordem.servicos().getFirst().id();
        var item = gestaoItens.adicionar(ordem.id(), servicoId, dados.itemEstoqueId(), 1, BigDecimal.ONE);
        OrdemDeServico aguardando = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        aguardando.gerarOrcamento();
        executarEmTransacao(() -> repositorioOrdens.salvar(aguardando));

        assertThrows(IllegalStateException.class,
                () -> gestaoItens.cancelar(ordem.id(), servicoId, item.id()));
        assertThrows(IllegalStateException.class,
                () -> gestaoItens.adicionar(ordem.id(), servicoId, dados.itemEstoqueId(), 1, BigDecimal.ONE));
        assertEquals(0, repositorioEstoque.buscarPorId(dados.itemEstoqueId()).orElseThrow().quantidadeDisponivel());

        OrdemDeServico aposAprovacao = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        aposAprovacao.aprovarOrcamento();
        executarEmTransacao(() -> repositorioOrdens.salvar(aposAprovacao));
        assertThrows(IllegalStateException.class, () -> gestaoItens.finalizarPeloAtendente(ordem.id()));
        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO,
                repositorioOrdens.buscarPorId(ordem.id()).orElseThrow().status());
    }

    @Test
    void mecanicoNaoIniciaServicoComItemPendenteEAtendenteEntregaSomenteOsFinalizados() {
        Dados dados = prepararDados();
        OrdemDeServico ordem = ordemEmDiagnostico(dados, 0);
        UUID servicoId = ordem.servicos().getFirst().id();
        gestaoItens.adicionar(ordem.id(), servicoId, dados.itemEstoqueId(), 1, BigDecimal.ONE);
        OrdemDeServico aguardando = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        aguardando.gerarOrcamento();
        aguardando.aprovarOrcamento();
        aguardando.iniciarExecucao();
        assertThrows(IllegalStateException.class, () -> aguardando.iniciarExecucaoServico(servicoId, Instant.now()));
        assertEquals(OrdemDeServico.Status.EM_EXECUCAO, aguardando.status());
        assertEquals(ServicoDaOS.SituacaoExecucao.NAO_INICIADO,
                aguardando.servicos().getFirst().situacaoExecucao());
        assertEquals(ItemDoServico.Status.PENDENTE, aguardando.servicos().getFirst().itens().getFirst().status());
        executarEmTransacao(() -> repositorioOrdens.salvar(aguardando));
        OrdemDeServico emExecucao = repositorioOrdens.buscarPorId(ordem.id()).orElseThrow();
        assertThrows(IllegalStateException.class, () -> emExecucao.concluirServico(servicoId, Instant.now()));
        assertThrows(IllegalStateException.class, emExecucao::finalizarExecucao);

        Dados dadosEntrega = prepararDados();
        OrdemDeServico entregue = ordemComServico(dadosEntrega);
        executarEmTransacao(() -> repositorioOrdens.salvar(entregue));
        assertThrows(IllegalStateException.class,
                () -> entregue.registrarEntrega(entregue.id(), dadosEntrega.cliente().id()));
        entregue.iniciarDiagnostico();
        entregue.gerarOrcamento();
        List<ResultadoDoCancelamentoDoItemDoServico> semEfeitos = entregue.finalizarPeloAtendente();
        assertTrue(semEfeitos.isEmpty());
        executarEmTransacao(() -> repositorioOrdens.salvar(entregue));
        OrdemDeServico finalizada = repositorioOrdens.buscarPorId(entregue.id()).orElseThrow();
        finalizada.registrarEntrega(finalizada.id(), dadosEntrega.cliente().id());
        executarEmTransacao(() -> repositorioOrdens.salvar(finalizada));
        assertEquals(OrdemDeServico.Status.ENTREGUE,
                repositorioOrdens.buscarPorId(entregue.id()).orElseThrow().status());
    }

    private Dados prepararDados() {
        UUID clienteId = UUID.randomUUID();
        UUID veiculoId = UUID.randomUUID();
        UUID servicoId = UUID.randomUUID();
        UUID itemEstoqueId = UUID.randomUUID();
        String documento = documentoValido();
        String placa = "TST" + String.format("%04d", SEQUENCIA_PLACAS.getAndIncrement());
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

    private void executarEmTransacao(Runnable operacao) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> operacao.run());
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

    private OrdemDeServico ordemEmDiagnostico(Dados dados, int quantidadeDisponivel) {
        OrdemDeServico ordem = ordemComServico(dados);
        ordem.iniciarDiagnostico();
        ItemEstoque estoque = ItemEstoque.restaurar(dados.itemEstoqueId(), "Filtro", ItemEstoque.Tipo.PECA,
                quantidadeDisponivel, List.of(), List.of());
        executarEmTransacao(() -> {
            repositorioEstoque.salvar(estoque);
            repositorioOrdens.salvar(ordem);
        });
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
