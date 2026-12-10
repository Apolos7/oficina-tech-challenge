package br.com.fiap.oficina.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class OrdemDeServico {
    public enum Status { RECEBIDA, FINALIZADA }
    public enum DecisaoOrcamento { PENDENTE, APROVADO, REPROVADO }

    private final UUID id;
    private final UUID clienteId;
    private final UUID veiculoId;
    private final List<ServicoDaOS> servicos = new ArrayList<>();
    private Status status = Status.RECEBIDA;
    private DecisaoOrcamento decisaoOrcamento = DecisaoOrcamento.PENDENTE;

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
    public DecisaoOrcamento decisaoOrcamento() { return decisaoOrcamento; }
    public List<ServicoDaOS> servicos() { return List.copyOf(servicos); }

    public ServicoDaOS adicionarServico(UUID servicoId, String descricao, java.math.BigDecimal precoAplicado) {
        validarAberta();
        ServicoDaOS servico = new ServicoDaOS(servicoId, descricao, precoAplicado);
        servicos.add(servico);
        return servico;
    }

    public ItemDoServico adicionarItem(UUID servicoDaOsId, UUID itemEstoqueId, int quantidade) {
        validarAberta();
        return buscarServico(servicoDaOsId).adicionarItem(itemEstoqueId, quantidade);
    }

    public void excluirItemPrevisto(UUID servicoDaOsId, UUID itemDoServicoId) {
        validarAberta();
        if (decisaoOrcamento != DecisaoOrcamento.PENDENTE) {
            throw new IllegalStateException("Item só pode ser excluído antes da decisão do orçamento");
        }
        buscarServico(servicoDaOsId).excluirItemPrevisto(itemDoServicoId);
    }

    public void registrarItemReservado(UUID servicoDaOsId, UUID itemDoServicoId) {
        validarAberta();
        if (decisaoOrcamento != DecisaoOrcamento.APROVADO) {
            throw new IllegalStateException("Reserva exige orçamento aprovado");
        }
        buscarItem(servicoDaOsId, itemDoServicoId).reservar();
    }

    public void registrarItemUtilizado(UUID servicoDaOsId, UUID itemDoServicoId) {
        validarAberta();
        buscarItem(servicoDaOsId, itemDoServicoId).utilizar();
    }

    public void reprovarOrcamento() {
        validarAberta();
        if (decisaoOrcamento != DecisaoOrcamento.PENDENTE) {
            throw new IllegalStateException("Orçamento já recebeu uma decisão");
        }
        for (ServicoDaOS servico : servicos) {
            servico.cancelarItensPrevistos();
        }
        decisaoOrcamento = DecisaoOrcamento.REPROVADO;
        status = Status.FINALIZADA;
    }

    public void aprovarOrcamento() {
        validarAberta();
        if (decisaoOrcamento != DecisaoOrcamento.PENDENTE) {
            throw new IllegalStateException("Orçamento já recebeu uma decisão");
        }
        decisaoOrcamento = DecisaoOrcamento.APROVADO;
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

    private void validarAberta() {
        if (status == Status.FINALIZADA) {
            throw new IllegalStateException("OS finalizada não permite alterações");
        }
    }
}
