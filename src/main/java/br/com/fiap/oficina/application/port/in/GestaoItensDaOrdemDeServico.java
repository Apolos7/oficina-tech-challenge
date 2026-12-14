package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.ordemservico.DadosItemDoServico;

import java.math.BigDecimal;
import java.util.UUID;

public interface GestaoItensDaOrdemDeServico {
    DadosItemDoServico adicionar(UUID ordemId, UUID servicoDaOsId, UUID itemEstoqueId,
                                 int quantidade, BigDecimal precoUnitarioAplicado);
    void cancelar(UUID ordemId, UUID servicoDaOsId, UUID itemDoServicoId);
    void reprovarOrcamento(UUID ordemId);
    void finalizarPeloAtendente(UUID ordemId);
    void recusarServicoAdicional(UUID ordemId, UUID servicoDaOsId);
}
