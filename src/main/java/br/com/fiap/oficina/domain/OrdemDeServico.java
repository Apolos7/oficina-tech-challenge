package br.com.fiap.oficina.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class OrdemDeServico {
    public enum Status { RECEBIDA, EM_DIAGNOSTICO, AGUARDANDO_APROVACAO, EM_EXECUCAO, FINALIZADA }

    private final UUID id;
    private final UUID clienteId;
    private final UUID veiculoId;
    private final List<ServicoDaOS> servicos = new ArrayList<>();
    private Status status = Status.RECEBIDA;
    private boolean orcamentoEnviado;
    private boolean decisaoInicialRegistrada;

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
    public Orcamento orcamento() { return Orcamento.calcular(servicos); }
    public List<ServicoDaOS> servicos() { return List.copyOf(servicos); }

    public ServicoDaOS adicionarServico(UUID servicoId, String descricao, BigDecimal precoAplicado) {
        validarAntesDoOrcamento();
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
        validarAntesDoOrcamento();
        return buscarServico(servicoDaOsId).adicionarItem(itemEstoqueId, quantidade, precoUnitarioAplicado);
    }

    public void excluirItemPrevisto(UUID servicoDaOsId, UUID itemDoServicoId) {
        validarAntesDoOrcamento();
        if (orcamentoEnviado) {
            throw new IllegalStateException("Item só pode ser excluído antes da decisão do orçamento");
        }
        buscarServico(servicoDaOsId).excluirItemPrevisto(itemDoServicoId);
    }

    public void registrarItemReservado(UUID servicoDaOsId, UUID itemDoServicoId) {
        if ((status != Status.AGUARDANDO_APROVACAO && status != Status.EM_EXECUCAO)
                || buscarServico(servicoDaOsId).situacaoOrcamentaria() != ServicoDaOS.SituacaoOrcamentaria.APROVADO) {
            throw new IllegalStateException("Reserva exige serviço da OS aprovado");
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
        if (status != Status.RECEBIDA) {
            throw new IllegalStateException("Diagnóstico só pode iniciar em OS recebida");
        }
        status = Status.EM_DIAGNOSTICO;
    }

    public Orcamento gerarOrcamento() {
        if (status != Status.EM_DIAGNOSTICO) {
            throw new IllegalStateException("Orçamento só pode ser gerado durante o diagnóstico");
        }
        if (orcamentoEnviado) {
            throw new IllegalStateException("Orçamento já foi enviado");
        }
        orcamentoEnviado = true;
        status = Status.AGUARDANDO_APROVACAO;
        return orcamento();
    }

    public void reprovarOrcamento() {
        validarDecisaoInicialDisponivel();
        servicos.stream()
                .filter(servico -> servico.situacaoOrcamentaria() == ServicoDaOS.SituacaoOrcamentaria.PENDENTE)
                .forEach(servico -> {
                    servico.recusarOrcamento();
                    servico.cancelarItensPrevistos();
                });
        decisaoInicialRegistrada = true;
        status = Status.FINALIZADA;
    }

    public void aprovarOrcamento() {
        validarDecisaoInicialDisponivel();
        servicos.stream()
                .filter(servico -> servico.situacaoOrcamentaria() == ServicoDaOS.SituacaoOrcamentaria.PENDENTE)
                .forEach(ServicoDaOS::aprovarOrcamento);
        decisaoInicialRegistrada = true;
    }

    public void iniciarExecucao() {
        if (status != Status.AGUARDANDO_APROVACAO || !decisaoInicialRegistrada
                || servicos.stream().anyMatch(servico -> servico.situacaoOrcamentaria() == ServicoDaOS.SituacaoOrcamentaria.PENDENTE)
                || servicos.stream().noneMatch(servico -> servico.situacaoOrcamentaria() == ServicoDaOS.SituacaoOrcamentaria.APROVADO)) {
            throw new IllegalStateException("Execução exige decisão aprovada do orçamento");
        }
        status = Status.EM_EXECUCAO;
    }

    public void iniciarExecucaoServico(UUID servicoDaOsId) {
        if (status != Status.EM_EXECUCAO) {
            throw new IllegalStateException("Serviço só pode iniciar durante execução da OS");
        }
        buscarServico(servicoDaOsId).iniciarExecucao();
    }

    public void concluirServico(UUID servicoDaOsId) {
        if (status != Status.EM_EXECUCAO) {
            throw new IllegalStateException("Serviço só pode ser concluído durante execução da OS");
        }
        buscarServico(servicoDaOsId).concluirExecucao();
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

    private void validarDecisaoInicialDisponivel() {
        if (status != Status.AGUARDANDO_APROVACAO || !orcamentoEnviado || decisaoInicialRegistrada) {
            throw new IllegalStateException("Orçamento não está aguardando decisão inicial");
        }
    }

    private void validarAntesDoOrcamento() {
        if ((status != Status.RECEBIDA && status != Status.EM_DIAGNOSTICO) || orcamentoEnviado) {
            throw new IllegalStateException("Serviços e itens só podem ser alterados antes do envio do orçamento");
        }
    }
}
