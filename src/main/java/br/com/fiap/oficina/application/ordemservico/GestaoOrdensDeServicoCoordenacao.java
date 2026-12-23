package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.application.port.in.GestaoItensDaOrdemDeServico;
import br.com.fiap.oficina.application.port.in.GestaoOrdensDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import br.com.fiap.oficina.application.port.out.RepositorioPriorizacao;
import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.ResultadoDoConsumoDoItemDoServico;
import br.com.fiap.oficina.domain.Servico;
import br.com.fiap.oficina.domain.ServicoDaOS;
import java.util.List;
import java.time.Clock;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

public final class GestaoOrdensDeServicoCoordenacao implements GestaoOrdensDeServico {
    private final RepositorioOrdensDeServico ordens;
    private final RepositorioClientes clientes;
    private final RepositorioServicos servicos;
    private final RepositorioItensEstoque itensEstoque;
    private final GestaoItensDaOrdemDeServico itens;
    private final RepositorioPriorizacao priorizacao;
    private final Clock relogio;
    private final PublicacaoDeNotificacoesDaOrdem notificacoes;

    public GestaoOrdensDeServicoCoordenacao(RepositorioOrdensDeServico ordens, RepositorioClientes clientes,
                                            RepositorioServicos servicos, RepositorioItensEstoque itensEstoque,
                                            GestaoItensDaOrdemDeServico itens,
                                            PublicacaoDeNotificacoesDaOrdem notificacoes, Clock relogio,
                                            RepositorioPriorizacao priorizacao) {
        this.ordens = ordens;
        this.clientes = clientes;
        this.servicos = servicos;
        this.itensEstoque = itensEstoque;
        this.itens = itens;
        this.priorizacao = priorizacao;
        this.relogio = Objects.requireNonNull(relogio);
        this.notificacoes = notificacoes;
    }

    @Override
    @TransacaoDeEscrita
    public UUID receber(UUID clienteId, UUID veiculoId, List<UUID> servicosSolicitados) {
        Objects.requireNonNull(servicosSolicitados, "Serviços solicitados são obrigatórios");
        if (servicosSolicitados.isEmpty()) {
            throw new IllegalArgumentException("A OS deve receber ao menos um serviço solicitado");
        }
        Cliente cliente = clientes.buscarPorId(Objects.requireNonNull(clienteId, "Cliente é obrigatório"))
                .orElseThrow(() -> new IllegalArgumentException("Cliente não encontrado"));
        OrdemDeServico ordem = OrdemDeServico.receber(cliente, Objects.requireNonNull(veiculoId, "Veículo é obrigatório"));
        servicosSolicitados.forEach(id -> adicionarServico(ordem, id, false));
        ordens.salvar(ordem);
        notificacoes.registrarAlteracoes(ordem, null);
        return ordem.id();
    }

    @Override
    @TransacaoDeEscrita
    public DadosServicoDaOS adicionarServicoSolicitado(UUID ordemId, UUID servicoId) {
        OrdemDeServico ordem = ordemParaAtualizacao(ordemId);
        var estadoAnterior = notificacoes.capturar(ordem);
        ServicoDaOS adicionado = adicionarServico(ordem, servicoId, false);
        ordens.salvar(ordem);
        notificacoes.registrarAlteracoes(ordem, estadoAnterior);
        return dados(adicionado);
    }

    @Override
    @TransacaoDeEscrita
    public void iniciarDiagnostico(UUID ordemId) {
        alterar(ordemId, OrdemDeServico::iniciarDiagnostico);
    }

    @Override
    @TransacaoDeEscrita
    public void iniciarDiagnosticoAdicional(UUID ordemId) {
        alterar(ordemId, OrdemDeServico::iniciarDiagnosticoAdicional);
    }

    @Override
    @TransacaoDeEscrita
    public DadosServicoDaOS adicionarServicoAdicional(UUID ordemId, UUID servicoId) {
        OrdemDeServico ordem = ordemParaAtualizacao(ordemId);
        var estadoAnterior = notificacoes.capturar(ordem);
        ServicoDaOS adicionado = adicionarServico(ordem, servicoId, true);
        ordens.salvar(ordem);
        notificacoes.registrarAlteracoes(ordem, estadoAnterior);
        return dados(adicionado);
    }

    @Override
    @TransacaoDeEscrita
    public DadosOrcamentoDaOS enviarOrcamento(UUID ordemId) {
        OrdemDeServico ordem = ordemParaAtualizacao(ordemId);
        var estadoAnterior = notificacoes.capturar(ordem);
        var orcamento = ordem.gerarOrcamento();
        ordens.salvar(ordem);
        notificacoes.registrarAlteracoes(ordem, estadoAnterior);
        return new DadosOrcamentoDaOS(ordem.id(), ordem.status(), orcamento.valorAprovado(), orcamento.valorPendente());
    }

    @Override
    @TransacaoDeEscrita
    public void aprovarOrcamento(UUID ordemId) {
        alterar(ordemId, OrdemDeServico::aprovarOrcamento);
    }

    @Override
    @TransacaoDeEscrita
    public void iniciarExecucao(UUID ordemId) {
        priorizacao.bloquear();
        alterar(ordemId, OrdemDeServico::iniciarExecucao);
        priorizacao.remover(ordemId);
    }

    @Override
    @TransacaoDeEscrita
    public void iniciarExecucaoServico(UUID ordemId, UUID servicoDaOsId) {
        alterar(ordemId, ordem -> ordem.iniciarExecucaoServico(servicoDaOsId, relogio.instant()));
    }

    @Override
    @TransacaoDeEscrita
    public void registrarConsumoItem(UUID ordemId, UUID servicoDaOsId, UUID itemDoServicoId) {
        OrdemDeServico ordem = ordemParaAtualizacao(ordemId);
        ResultadoDoConsumoDoItemDoServico resultado = ordem.registrarItemUtilizado(servicoDaOsId, itemDoServicoId);
        var estoque = itensEstoque.buscarParaAtualizacao(resultado.itemEstoqueId())
                .orElseThrow(() -> new IllegalArgumentException("Item de Estoque não encontrado"));
        ordens.salvar(ordem);
        itensEstoque.salvar(estoque);
    }

    @Override
    @TransacaoDeEscrita
    public void concluirServico(UUID ordemId, UUID servicoDaOsId) {
        alterar(ordemId, ordem -> ordem.concluirServico(servicoDaOsId, relogio.instant()));
    }

    @Override
    @TransacaoDeEscrita
    public void finalizarExecucao(UUID ordemId) {
        alterar(ordemId, OrdemDeServico::finalizarExecucao);
    }

    @Override
    @TransacaoDeEscrita
    public void registrarEntrega(UUID ordemId, UUID numeroOrdem, UUID clienteIdentificado) {
        alterar(ordemId, ordem -> ordem.registrarEntrega(numeroOrdem, clienteIdentificado));
    }

    @Override
    @TransacaoDeEscrita
    public void reprovarOrcamento(UUID ordemId) {
        itens.reprovarOrcamento(ordemId);
    }

    @Override
    @TransacaoDeEscrita
    public void finalizarPeloAtendente(UUID ordemId) {
        itens.finalizarPeloAtendente(ordemId);
    }

    @Override
    @TransacaoDeEscrita
    public void aprovarServicoAdicional(UUID ordemId, UUID servicoDaOsId) {
        alterar(ordemId, ordem -> ordem.aprovarServicoAdicional(servicoDaOsId));
    }

    @Override
    @TransacaoDeEscrita
    public void recusarServicoAdicional(UUID ordemId, UUID servicoDaOsId) {
        itens.recusarServicoAdicional(ordemId, servicoDaOsId);
    }

    private ServicoDaOS adicionarServico(OrdemDeServico ordem, UUID servicoId, boolean adicional) {
        Servico servico = servicos.buscarPorId(Objects.requireNonNull(servicoId, "Serviço é obrigatório"))
                .orElseThrow(() -> new IllegalArgumentException("Serviço não encontrado"));
        return adicional
                ? ordem.adicionarServicoAdicional(servico.id(), servico.descricao(), servico.preco())
                : ordem.adicionarServico(servico.id(), servico.descricao(), servico.preco());
    }

    private DadosServicoDaOS dados(ServicoDaOS servico) {
        return new DadosServicoDaOS(servico.id(), servico.servicoId(), servico.descricao(), servico.precoAplicado(),
                servico.adicional(), servico.situacaoOrcamentaria());
    }

    private void alterar(UUID ordemId, Consumer<OrdemDeServico> operacao) {
        OrdemDeServico ordem = ordemParaAtualizacao(ordemId);
        var estadoAnterior = notificacoes.capturar(ordem);
        operacao.accept(ordem);
        ordens.salvar(ordem);
        notificacoes.registrarAlteracoes(ordem, estadoAnterior);
    }

    private OrdemDeServico ordemParaAtualizacao(UUID id) {
        return ordens.buscarParaAtualizacao(Objects.requireNonNull(id, "Ordem de Serviço é obrigatória"))
                .orElseThrow(() -> new IllegalArgumentException("Ordem de Serviço não encontrada"));
    }
}
