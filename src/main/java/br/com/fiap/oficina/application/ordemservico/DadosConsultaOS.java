package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.domain.OrdemDeServico;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record DadosConsultaOS(UUID id, Cliente cliente, Veiculo veiculo, OrdemDeServico.Status status,
                              List<Servico> servicos, DadosOrcamentoDaOS orcamento, List<Pendencia> pendencias) {
    public record Cliente(UUID id, String nome, String documento) { }
    public record Veiculo(UUID id, String placa, String marca, String modelo, int ano) { }
    public record Resumo(UUID id, Cliente cliente, Veiculo veiculo, OrdemDeServico.Status status) { }
    public record Servico(UUID id, UUID servicoId, String descricao, BigDecimal precoAplicado, boolean adicional,
                          String situacaoOrcamentaria, String situacaoExecucao, List<Item> itens) { }
    public record Item(UUID id, UUID itemEstoqueId, String descricao, int quantidade, BigDecimal precoUnitario,
                       String status) { }
    public record Pendencia(UUID itemEstoqueId, UUID itemDoServicoId, int quantidade) { }
}
