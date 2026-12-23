package br.com.fiap.oficina.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class OrdemDeServico {
    public enum Status { RECEBIDA, EM_DIAGNOSTICO, AGUARDANDO_APROVACAO, EM_EXECUCAO, FINALIZADA, ENTREGUE }
    public enum FormaEncerramento { REPROVACAO_ORCAMENTO_INICIAL, ENCERRAMENTO_ATENDENTE, CONCLUSAO_SERVICOS }

    private final UUID id;
    private final UUID clienteId;
    private final UUID veiculoId;
    private final List<ServicoDaOS> servicos = new ArrayList<>();
    private Status status = Status.RECEBIDA;
    private boolean orcamentoEnviado;
    private boolean decisaoInicialRegistrada;
    private boolean rodadaAdicionalEmAvaliacao;
    private FormaEncerramento formaEncerramento;

    private OrdemDeServico(UUID id, UUID clienteId, UUID veiculoId) {
        this.id = id;
        this.clienteId = clienteId;
        this.veiculoId = veiculoId;
    }

    private OrdemDeServico(UUID id, UUID clienteId, UUID veiculoId, List<ServicoDaOS> servicos, Status status,
                          boolean orcamentoEnviado, boolean decisaoInicialRegistrada,
                          boolean rodadaAdicionalEmAvaliacao, FormaEncerramento formaEncerramento) {
        this(id, clienteId, veiculoId);
        this.servicos.addAll(servicos);
        this.status = Objects.requireNonNull(status, "Status é obrigatório");
        this.orcamentoEnviado = orcamentoEnviado;
        this.decisaoInicialRegistrada = decisaoInicialRegistrada;
        this.rodadaAdicionalEmAvaliacao = rodadaAdicionalEmAvaliacao;
        this.formaEncerramento = formaEncerramento;
    }

    public static OrdemDeServico restaurar(UUID id, UUID clienteId, UUID veiculoId, List<ServicoDaOS> servicos,
                                           Status status, boolean orcamentoEnviado,
                                           boolean decisaoInicialRegistrada, boolean rodadaAdicionalEmAvaliacao,
                                           FormaEncerramento formaEncerramento) {
        return new OrdemDeServico(Objects.requireNonNull(id), Objects.requireNonNull(clienteId),
                Objects.requireNonNull(veiculoId), servicos, status, orcamentoEnviado,
                decisaoInicialRegistrada, rodadaAdicionalEmAvaliacao, formaEncerramento);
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
    public FormaEncerramento formaEncerramento() { return formaEncerramento; }
    public boolean enviado() { return orcamentoEnviado; }
    public boolean decisaoInicialRegistrada() { return decisaoInicialRegistrada; }
    public boolean rodadaAdicionalEmAvaliacao() { return rodadaAdicionalEmAvaliacao; }
    public Orcamento orcamento() { return Orcamento.calcular(servicos); }
    public List<ServicoDaOS> servicos() { return List.copyOf(servicos); }

    public ServicoDaOS adicionarServico(UUID servicoId, String descricao, BigDecimal precoAplicado) {
        if (status != Status.RECEBIDA) {
            throw new IllegalStateException("Serviço solicitado só pode ser incluído na recepção da OS");
        }
        ServicoDaOS servico = new ServicoDaOS(servicoId, descricao, precoAplicado, false);
        servicos.add(servico);
        return servico;
    }

    public ServicoDaOS adicionarServicoAdicional(UUID servicoId, String descricao, BigDecimal precoAplicado) {
        if (status != Status.EM_DIAGNOSTICO) {
            throw new IllegalStateException("Serviço adicional só pode ser incluído durante diagnóstico");
        }
        ServicoDaOS servico = new ServicoDaOS(servicoId, descricao, precoAplicado, true);
        servicos.add(servico);
        return servico;
    }

    public ItemDoServico adicionarItem(UUID servicoDaOsId, UUID itemEstoqueId, int quantidade, BigDecimal precoUnitarioAplicado) {
        validarDiagnostico();
        ServicoDaOS servico = buscarServico(servicoDaOsId);
        if (!servico.estaPendente()) {
            throw new IllegalStateException("Itens só podem ser alterados em serviço ainda não aprovado");
        }
        return servico.adicionarItem(itemEstoqueId, quantidade, precoUnitarioAplicado);
    }

    public ResultadoDoCancelamentoDoItemDoServico cancelarItem(UUID servicoDaOsId, UUID itemDoServicoId) {
        validarDiagnostico();
        ServicoDaOS servico = buscarServico(servicoDaOsId);
        if (!servico.estaPendente()) {
            throw new IllegalStateException("Item só pode ser excluído de serviço ainda não aprovado");
        }
        return servico.cancelarItem(itemDoServicoId);
    }

    public void registrarItemReservado(UUID servicoDaOsId, UUID itemDoServicoId) {
        ServicoDaOS servico = buscarServico(servicoDaOsId);
        boolean reservaDuranteDiagnostico = status == Status.EM_DIAGNOSTICO
                && servico.estaPendente();
        boolean reservaDeServicoAprovado = (status == Status.AGUARDANDO_APROVACAO || status == Status.EM_EXECUCAO)
                && servico.estaAprovado();
        if (!reservaDuranteDiagnostico && !reservaDeServicoAprovado) {
            throw new IllegalStateException("Reserva exige diagnóstico ativo ou serviço da OS aprovado");
        }
        servico.reservarItem(itemDoServicoId);
    }

    public boolean itemPendenteDeServicoAprovado(UUID itemDoServicoId) {
        ServicoDaOS servico = buscarServicoDoItem(itemDoServicoId);
        return servico.estaAprovado()
                && servico.itemPendente(itemDoServicoId);
    }

    public void registrarReservaDePedidoDeCompra(UUID itemDoServicoId) {
        if (status != Status.AGUARDANDO_APROVACAO && status != Status.EM_EXECUCAO) {
            throw new IllegalStateException("Recebimento exige orçamento aprovado e OS ativa");
        }
        ServicoDaOS servico = buscarServicoDoItem(itemDoServicoId);
        if (!servico.estaAprovado()) {
            throw new IllegalStateException("Pedido de compra exige serviço da OS aprovado");
        }
        servico.reservarItem(itemDoServicoId);
    }

    public ResultadoDoConsumoDoItemDoServico registrarItemUtilizado(UUID servicoDaOsId, UUID itemDoServicoId) {
        if (status != Status.EM_EXECUCAO) {
            throw new IllegalStateException("Execução exige orçamento aprovado e OS em execução");
        }
        ServicoDaOS servico = buscarServico(servicoDaOsId);
        ItemDoServico item = servico.item(itemDoServicoId);
        servico.utilizarItem(itemDoServicoId);
        return new ResultadoDoConsumoDoItemDoServico(item.itemEstoqueId(), item.id(), item.quantidade());
    }

    public void iniciarDiagnostico() {
        if (status != Status.RECEBIDA || servicos.isEmpty()) {
            throw new IllegalStateException("Diagnóstico só pode iniciar em OS recebida");
        }
        status = Status.EM_DIAGNOSTICO;
    }

    public void iniciarDiagnosticoAdicional() {
        if (status != Status.EM_EXECUCAO) {
            throw new IllegalStateException("Diagnóstico adicional só pode iniciar durante a execução");
        }
        status = Status.EM_DIAGNOSTICO;
    }

    public Orcamento gerarOrcamento() {
        if (status != Status.EM_DIAGNOSTICO) {
            throw new IllegalStateException("Orçamento só pode ser gerado durante o diagnóstico");
        }
        if (servicos.isEmpty()) {
            throw new IllegalStateException("Orçamento exige ao menos um serviço da OS");
        }
        if (decisaoInicialRegistrada && servicos.stream().noneMatch(this::adicionalPendente)) {
            throw new IllegalStateException("Rodada adicional exige ao menos um serviço adicional pendente");
        }
        rodadaAdicionalEmAvaliacao = decisaoInicialRegistrada;
        orcamentoEnviado = true;
        status = Status.AGUARDANDO_APROVACAO;
        return orcamento();
    }

    public List<ResultadoDoCancelamentoDoItemDoServico> reprovarOrcamento() {
        validarDecisaoInicialDisponivel();
        List<ResultadoDoCancelamentoDoItemDoServico> resultados = new ArrayList<>();
        servicos.stream()
                .filter(ServicoDaOS::estaPendente)
                .forEach(servico -> {
                    servico.recusarOrcamento();
                    resultados.addAll(servico.cancelarItensAtivos());
                });
        decisaoInicialRegistrada = true;
        formaEncerramento = FormaEncerramento.REPROVACAO_ORCAMENTO_INICIAL;
        status = Status.FINALIZADA;
        return List.copyOf(resultados);
    }

    public void aprovarOrcamento() {
        validarDecisaoInicialDisponivel();
        servicos.stream()
                .filter(ServicoDaOS::estaPendente)
                .forEach(ServicoDaOS::aprovarOrcamento);
        decisaoInicialRegistrada = true;
    }

    public void aprovarServicoAdicional(UUID servicoDaOsId) {
        ServicoDaOS servico = validarDecisaoAdicional(servicoDaOsId);
        servico.aprovarOrcamento();
        retornarAExecucaoSeDecisoesAdicionaisConcluidas();
    }

    public List<ResultadoDoCancelamentoDoItemDoServico> recusarServicoAdicional(UUID servicoDaOsId) {
        ServicoDaOS servico = validarDecisaoAdicional(servicoDaOsId);
        servico.recusarOrcamento();
        List<ResultadoDoCancelamentoDoItemDoServico> resultados = servico.cancelarItensAtivos();
        retornarAExecucaoSeDecisoesAdicionaisConcluidas();
        return resultados;
    }

    public void iniciarExecucao() {
        if (!podeIniciarExecucao()) {
            throw new IllegalStateException("Execução exige decisão aprovada do orçamento");
        }
        status = Status.EM_EXECUCAO;
    }

    public boolean podeIniciarExecucao() {
        return status == Status.AGUARDANDO_APROVACAO && decisaoInicialRegistrada
                && servicos.stream().noneMatch(ServicoDaOS::estaPendente)
                && servicos.stream().anyMatch(ServicoDaOS::estaAprovado);
    }

    public void iniciarExecucaoServico(UUID servicoDaOsId, Instant instante) {
        if (status != Status.EM_EXECUCAO) {
            throw new IllegalStateException("Serviço só pode iniciar durante execução da OS");
        }
        buscarServico(servicoDaOsId).iniciarExecucao(instante);
    }

    public void concluirServico(UUID servicoDaOsId, Instant instante) {
        if (status != Status.EM_EXECUCAO) {
            throw new IllegalStateException("Serviço só pode ser concluído durante execução da OS");
        }
        buscarServico(servicoDaOsId).concluirExecucao(instante);
    }

    public void finalizarExecucao() {
        if (status != Status.EM_EXECUCAO || servicos.stream()
                .filter(ServicoDaOS::estaAprovado)
                .anyMatch(servico -> !servico.estaConcluido())) {
            throw new IllegalStateException("Todos os serviços aprovados devem ser concluídos antes de finalizar a OS");
        }
        formaEncerramento = FormaEncerramento.CONCLUSAO_SERVICOS;
        status = Status.FINALIZADA;
    }

    public List<ResultadoDoCancelamentoDoItemDoServico> finalizarPeloAtendente() {
        if (status != Status.AGUARDANDO_APROVACAO || decisaoInicialRegistrada) {
            throw new IllegalStateException("Atendente só pode finalizar antes da primeira decisão do orçamento");
        }
        List<ResultadoDoCancelamentoDoItemDoServico> resultados = servicos.stream()
                .flatMap(servico -> servico.cancelarItensAtivos().stream())
                .toList();
        formaEncerramento = FormaEncerramento.ENCERRAMENTO_ATENDENTE;
        status = Status.FINALIZADA;
        return resultados;
    }

    public void registrarEntrega(UUID numeroOrdem, UUID clienteIdentificado) {
        if (status != Status.FINALIZADA) {
            throw new IllegalStateException("Entrega exige OS finalizada");
        }
        if (!id.equals(Objects.requireNonNull(numeroOrdem, "Número da OS é obrigatório"))
                || !clienteId.equals(Objects.requireNonNull(clienteIdentificado, "Identificação do cliente é obrigatória"))) {
            throw new IllegalArgumentException("Número da OS ou cliente não corresponde ao atendimento");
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

    private ServicoDaOS buscarServicoDoItem(UUID itemDoServicoId) {
        Objects.requireNonNull(itemDoServicoId, "Item do serviço é obrigatório");
        return servicos.stream()
                .filter(servico -> servico.possuiItem(itemDoServicoId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Item do serviço não pertence à OS"));
    }

    private void validarDecisaoInicialDisponivel() {
        if (status != Status.AGUARDANDO_APROVACAO || !orcamentoEnviado || decisaoInicialRegistrada) {
            throw new IllegalStateException("Orçamento não está aguardando decisão inicial");
        }
    }

    private ServicoDaOS validarDecisaoAdicional(UUID servicoDaOsId) {
        if (status != Status.AGUARDANDO_APROVACAO || !decisaoInicialRegistrada || !rodadaAdicionalEmAvaliacao) {
            throw new IllegalStateException("Não há rodada adicional aguardando decisões");
        }
        ServicoDaOS servico = buscarServico(servicoDaOsId);
        if (!servico.adicional() || !servico.estaPendente()) {
            throw new IllegalStateException("Somente serviço adicional pendente pode receber decisão");
        }
        return servico;
    }

    private boolean adicionalPendente(ServicoDaOS servico) {
        return servico.adicional()
                && servico.estaPendente();
    }

    private void retornarAExecucaoSeDecisoesAdicionaisConcluidas() {
        if (servicos.stream().noneMatch(this::adicionalPendente)) {
            rodadaAdicionalEmAvaliacao = false;
            status = Status.EM_EXECUCAO;
        }
    }

    private void validarDiagnostico() {
        if (status != Status.EM_DIAGNOSTICO) {
            throw new IllegalStateException("Serviços e itens só podem ser alterados durante diagnóstico");
        }
    }
}
