package br.com.fiap.oficina.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.math.BigDecimal;

public final class OrdemDeServico {
    public enum Status { RECEBIDA, EM_DIAGNOSTICO, AGUARDANDO_APROVACAO, EM_EXECUCAO, FINALIZADA, ENTREGUE }
    public enum FormaEncerramento { REJEICAO_INICIAL, ATENDENTE_ANTES_DA_DECISAO, MECANICO }

    private final UUID id;
    private final UUID clienteId;
    private final UUID veiculoId;
    private final List<ServicoDaOS> servicos = new ArrayList<>();
    private Status status = Status.RECEBIDA;
    private Orcamento orcamento;
    private int rodadaOrcamento;
    private boolean decisaoOrcamentoInicialRegistrada;
    private FormaEncerramento formaEncerramento;

    private OrdemDeServico(UUID id, UUID clienteId, UUID veiculoId) {
        this.id = id;
        this.clienteId = clienteId;
        this.veiculoId = veiculoId;
    }

    public static OrdemDeServico receber(Cliente cliente, UUID veiculoId) {
        Objects.requireNonNull(cliente, "Cliente é obrigatório");
        Objects.requireNonNull(veiculoId, "Veículo é obrigatório");
        if (!cliente.possuiVeiculo(veiculoId)) {
            throw new IllegalArgumentException("Veículo não vinculado ao cliente");
        }
        return new OrdemDeServico(UUID.randomUUID(), cliente.id(), veiculoId);
    }

    public UUID id() { return id; }
    public UUID clienteId() { return clienteId; }
    public UUID veiculoId() { return veiculoId; }
    public Status status() { return status; }
    public Orcamento orcamento() { return orcamento; }
    public int rodadaOrcamento() { return rodadaOrcamento; }
    public FormaEncerramento formaEncerramento() { return formaEncerramento; }
    public List<ServicoDaOS> servicos() { return List.copyOf(servicos); }

    public BigDecimal totalAprovado() {
        return totalPorSituacao(ServicoDaOS.SituacaoOrcamentaria.APROVADO);
    }

    public BigDecimal totalPendente() {
        return totalPorSituacao(ServicoDaOS.SituacaoOrcamentaria.PENDENTE);
    }

    public ServicoDaOS adicionarServico(UUID servicoId, String descricao, java.math.BigDecimal precoAplicado) {
        if (status != Status.RECEBIDA) {
            throw new IllegalStateException("Serviços solicitados só podem ser registrados com a OS recebida");
        }
        ServicoDaOS servico = new ServicoDaOS(servicoId, descricao, precoAplicado, false, 1);
        servicos.add(servico);
        return servico;
    }

    public ServicoDaOS adicionarServicoAdicional(UUID servicoId, String descricao, BigDecimal precoAplicado) {
        if (status != Status.EM_DIAGNOSTICO) {
            throw new IllegalStateException("Serviços adicionais só podem ser registrados durante o diagnóstico");
        }
        int rodada = rodadaOrcamento == 0 ? 1 : rodadaOrcamento + 1;
        ServicoDaOS servico = new ServicoDaOS(servicoId, descricao, precoAplicado, true, rodada);
        servicos.add(servico);
        return servico;
    }

    public ItemDoServico adicionarItem(UUID servicoDaOsId, UUID itemEstoqueId, int quantidade, java.math.BigDecimal precoUnitarioAplicado) {
        validarAntesDoOrcamento();
        return buscarServico(servicoDaOsId).adicionarItem(itemEstoqueId, quantidade, precoUnitarioAplicado);
    }

    public void excluirItemPrevisto(UUID servicoDaOsId, UUID itemDoServicoId) {
        validarAntesDoOrcamento();
        if (orcamento != null) {
            throw new IllegalStateException("Item só pode ser excluído antes da decisão do orçamento");
        }
        buscarServico(servicoDaOsId).excluirItemPrevisto(itemDoServicoId);
    }

    public void registrarItemReservado(UUID servicoDaOsId, UUID itemDoServicoId) {
        if ((status != Status.AGUARDANDO_APROVACAO && status != Status.EM_EXECUCAO)
                || orcamento == null || !orcamento.aprovado()) {
            throw new IllegalStateException("Reserva exige orçamento aprovado");
        }
        buscarItem(servicoDaOsId, itemDoServicoId).reservar();
    }

    public void registrarItemUtilizado(UUID servicoDaOsId, UUID itemDoServicoId) {
        if (status != Status.EM_EXECUCAO) {
            throw new IllegalStateException("Execução exige orçamento aprovado e OS em execução");
        }
        buscarItem(servicoDaOsId, itemDoServicoId).utilizar();
    }

    public void iniciarDiagnostico() {
        if (status == Status.RECEBIDA) {
            if (servicos.isEmpty()) throw new IllegalStateException("A OS precisa de ao menos um serviço para iniciar o diagnóstico");
        } else if (status != Status.EM_EXECUCAO || !decisaoOrcamentoInicialRegistrada) {
            throw new IllegalStateException("Diagnóstico só pode iniciar em OS recebida ou em execução");
        }
        status = Status.EM_DIAGNOSTICO;
    }

    public Orcamento gerarOrcamento() {
        if (status != Status.EM_DIAGNOSTICO) {
            throw new IllegalStateException("Orçamento só pode ser gerado durante o diagnóstico");
        }
        int proximaRodada = rodadaOrcamento + 1;
        List<ServicoDaOS> servicosDaRodada = servicos.stream()
                .filter(servico -> servico.rodadaOrcamento() == proximaRodada)
                .filter(servico -> servico.situacaoOrcamentaria() == ServicoDaOS.SituacaoOrcamentaria.PENDENTE)
                .toList();
        if (servicosDaRodada.isEmpty()) throw new IllegalStateException("A rodada exige ao menos um serviço pendente");
        rodadaOrcamento = proximaRodada;
        orcamento = Orcamento.gerar(servicosDaRodada);
        status = Status.AGUARDANDO_APROVACAO;
        return orcamento;
    }

    public void reprovarOrcamento() {
        if (status != Status.AGUARDANDO_APROVACAO || orcamento == null
                || rodadaOrcamento != 1 || decisaoOrcamentoInicialRegistrada
                || orcamento.status() != Orcamento.Status.AGUARDANDO_APROVACAO) {
            throw new IllegalStateException("Orçamento já recebeu uma decisão");
        }
        servicos.stream().filter(servico -> servico.situacaoOrcamentaria() == ServicoDaOS.SituacaoOrcamentaria.PENDENTE)
                .forEach(ServicoDaOS::recusar);
        orcamento.reprovar();
        status = Status.FINALIZADA;
        formaEncerramento = FormaEncerramento.REJEICAO_INICIAL;
    }

    public void aprovarOrcamento() {
        if (status != Status.AGUARDANDO_APROVACAO || orcamento == null
                || rodadaOrcamento != 1 || decisaoOrcamentoInicialRegistrada
                || orcamento.status() != Orcamento.Status.AGUARDANDO_APROVACAO) {
            throw new IllegalStateException("Orçamento já recebeu uma decisão");
        }
        orcamento.aprovar();
        servicos.stream().filter(servico -> servico.situacaoOrcamentaria() == ServicoDaOS.SituacaoOrcamentaria.PENDENTE)
                .filter(servico -> servico.rodadaOrcamento() == rodadaOrcamento)
                .forEach(ServicoDaOS::aprovar);
        decisaoOrcamentoInicialRegistrada = true;
    }

    public void iniciarExecucao() {
        if (status != Status.AGUARDANDO_APROVACAO || orcamento == null || rodadaOrcamento != 1
                || !decisaoOrcamentoInicialRegistrada || !orcamento.aprovado()) {
            throw new IllegalStateException("Execução exige orçamento aprovado");
        }
        status = Status.EM_EXECUCAO;
    }

    public void aprovarServicoAdicional(UUID servicoDaOsId) {
        validarDecisaoDeAdicional();
        ServicoDaOS servico = buscarServico(servicoDaOsId);
        validarServicoAdicionalDaRodada(servico);
        servico.aprovar();
        concluirRodadaDeAdicionaisSeResolvida();
    }

    public void recusarServicoAdicional(UUID servicoDaOsId) {
        validarDecisaoDeAdicional();
        ServicoDaOS servico = buscarServico(servicoDaOsId);
        validarServicoAdicionalDaRodada(servico);
        servico.recusar();
        concluirRodadaDeAdicionaisSeResolvida();
    }

    public void iniciarExecucaoServico(UUID servicoDaOsId) {
        ServicoDaOS servico = buscarServico(servicoDaOsId);
        if (servico.situacaoOrcamentaria() != ServicoDaOS.SituacaoOrcamentaria.APROVADO) {
            throw new IllegalStateException("Somente serviço aprovado pode ser executado");
        }
        if (status != Status.EM_EXECUCAO) throw new IllegalStateException("OS não está em execução");
        servico.iniciarExecucao();
    }

    public void concluirExecucaoServico(UUID servicoDaOsId) {
        if (status != Status.EM_EXECUCAO) throw new IllegalStateException("OS não está em execução");
        buscarServico(servicoDaOsId).concluirExecucao();
    }

    public void finalizarPeloAtendenteAntesDaDecisao() {
        if (status != Status.AGUARDANDO_APROVACAO || rodadaOrcamento != 1
                || decisaoOrcamentoInicialRegistrada || orcamento == null
                || orcamento.status() != Orcamento.Status.AGUARDANDO_APROVACAO) {
            throw new IllegalStateException("Atendente só pode encerrar antes da decisão inicial do cliente");
        }
        servicos.stream().filter(servico -> servico.situacaoOrcamentaria() == ServicoDaOS.SituacaoOrcamentaria.PENDENTE)
                .forEach(ServicoDaOS::recusar);
        orcamento.reprovar();
        status = Status.FINALIZADA;
        formaEncerramento = FormaEncerramento.ATENDENTE_ANTES_DA_DECISAO;
    }

    public void finalizarPeloMecanico() {
        if (status != Status.EM_EXECUCAO) throw new IllegalStateException("OS precisa estar em execução");
        boolean todosConcluidos = servicos.stream()
                .filter(servico -> servico.situacaoOrcamentaria() == ServicoDaOS.SituacaoOrcamentaria.APROVADO)
                .allMatch(servico -> servico.situacaoExecucao() == ServicoDaOS.SituacaoExecucao.CONCLUIDO);
        if (!todosConcluidos) throw new IllegalStateException("Todos os serviços aprovados precisam ser concluídos");
        status = Status.FINALIZADA;
        formaEncerramento = FormaEncerramento.MECANICO;
    }

    public void registrarEntrega(UUID numeroOrdem, UUID clienteIdInformado) {
        if (status != Status.FINALIZADA) throw new IllegalStateException("Somente OS finalizada pode ser entregue");
        if (!id.equals(numeroOrdem) || !clienteId.equals(clienteIdInformado)) {
            throw new IllegalArgumentException("Número da OS e cliente não correspondem");
        }
        status = Status.ENTREGUE;
    }

    private ServicoDaOS buscarServico(UUID id) {
        Objects.requireNonNull(id, "Serviço da OS é obrigatório");
        return servicos.stream()
                .filter(servico -> servico.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Serviço não pertence à OS"));
    }

    private ItemDoServico buscarItem(UUID servicoDaOsId, UUID itemDoServicoId) {
        return buscarServico(servicoDaOsId).item(itemDoServicoId);
    }

    private BigDecimal totalPorSituacao(ServicoDaOS.SituacaoOrcamentaria situacao) {
        return servicos.stream()
                .filter(servico -> servico.situacaoOrcamentaria() == situacao)
                .map(ServicoDaOS::valorTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void validarDecisaoDeAdicional() {
        if (status != Status.AGUARDANDO_APROVACAO || rodadaOrcamento <= 1 || orcamento == null
                || orcamento.status() != Orcamento.Status.AGUARDANDO_APROVACAO) {
            throw new IllegalStateException("Decisão individual exige orçamento adicional aguardando aprovação");
        }
    }

    private void validarServicoAdicionalDaRodada(ServicoDaOS servico) {
        if (!servico.adicional() || servico.rodadaOrcamento() != rodadaOrcamento
                || servico.situacaoOrcamentaria() != ServicoDaOS.SituacaoOrcamentaria.PENDENTE) {
            throw new IllegalArgumentException("Serviço não está pendente nesta rodada adicional");
        }
    }

    private void concluirRodadaDeAdicionaisSeResolvida() {
        boolean existemPendentes = servicos.stream()
                .anyMatch(servico -> servico.rodadaOrcamento() == rodadaOrcamento
                        && servico.situacaoOrcamentaria() == ServicoDaOS.SituacaoOrcamentaria.PENDENTE);
        if (!existemPendentes) {
            orcamento.concluirDecisoesDosServicos();
            status = Status.EM_EXECUCAO;
        }
    }

    private void validarAntesDoOrcamento() {
        if (status != Status.RECEBIDA && status != Status.EM_DIAGNOSTICO) {
            throw new IllegalStateException("Serviços e itens só podem ser alterados antes da geração do orçamento");
        }
    }
}
