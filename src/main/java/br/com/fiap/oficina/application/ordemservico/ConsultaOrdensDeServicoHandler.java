package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.application.TransacaoDeLeitura;
import br.com.fiap.oficina.application.port.in.ConsultaOrcamentoDaOS;
import br.com.fiap.oficina.application.port.in.ConsultaOrdensDeServico;
import br.com.fiap.oficina.application.port.out.LeituraOrdensDeServico;
import br.com.fiap.oficina.domain.OrdemDeServico;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class ConsultaOrdensDeServicoHandler implements ConsultaOrdensDeServico {
    private final LeituraOrdensDeServico leitura;
    private final ConsultaOrcamentoDaOS orcamentos;
    public ConsultaOrdensDeServicoHandler(LeituraOrdensDeServico leitura, ConsultaOrcamentoDaOS orcamentos) {
        this.leitura = leitura; this.orcamentos = orcamentos;
    }
    @Override @TransacaoDeLeitura
    public List<DadosConsultaOS.Resumo> listar(UUID clienteId, UUID veiculoId, OrdemDeServico.Status status) {
        return leitura.listar(clienteId, veiculoId, status);
    }
    @Override @TransacaoDeLeitura
    public Optional<DadosConsultaOS> consultar(UUID id) {
        return leitura.resumo(id).map(r -> new DadosConsultaOS(r.id(), r.cliente(), r.veiculo(), r.status(),
                leitura.servicos(id), orcamentos.consultar(id).orElseThrow(), leitura.pendencias(id)));
    }
    @Override @TransacaoDeLeitura
    public Optional<List<DadosVinculoItemEstoque>> consultarVinculosDoItemEstoque(UUID itemEstoqueId) {
        return leitura.vinculosDoItemEstoque(itemEstoqueId);
    }
}
