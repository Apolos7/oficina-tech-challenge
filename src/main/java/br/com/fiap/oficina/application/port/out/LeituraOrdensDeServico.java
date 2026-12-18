package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.application.ordemservico.DadosConsultaOS;
import br.com.fiap.oficina.application.ordemservico.DadosVinculoItemEstoque;
import br.com.fiap.oficina.domain.OrdemDeServico;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeituraOrdensDeServico {
    List<DadosConsultaOS.Resumo> listar(UUID clienteId, UUID veiculoId, OrdemDeServico.Status status);
    Optional<DadosConsultaOS.Resumo> resumo(UUID id);
    List<DadosConsultaOS.Servico> servicos(UUID id);
    List<DadosConsultaOS.Pendencia> pendencias(UUID id);
    Optional<List<DadosVinculoItemEstoque>> vinculosDoItemEstoque(UUID itemEstoqueId);
}
