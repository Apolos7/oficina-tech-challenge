package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.ordemservico.DadosConsultaOS;
import br.com.fiap.oficina.application.ordemservico.DadosVinculoItemEstoque;
import br.com.fiap.oficina.domain.OrdemDeServico;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConsultaOrdensDeServico {
    List<DadosConsultaOS.Resumo> listar(UUID clienteId, UUID veiculoId, OrdemDeServico.Status status);
    Optional<DadosConsultaOS> consultar(UUID id);
    Optional<DadosConsultaOS> consultar(UUID id, UUID clienteId);
    boolean pertenceCliente(UUID ordemId, UUID clienteId);
    Optional<List<DadosVinculoItemEstoque>> consultarVinculosDoItemEstoque(UUID itemEstoqueId);
}
