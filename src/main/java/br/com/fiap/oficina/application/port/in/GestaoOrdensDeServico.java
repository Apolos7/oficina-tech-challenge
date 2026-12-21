package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.ordemservico.DadosOrcamentoDaOS;
import br.com.fiap.oficina.application.ordemservico.DadosServicoDaOS;
import java.util.List;
import java.util.UUID;

public interface GestaoOrdensDeServico {
    UUID receber(UUID clienteId, UUID veiculoId, List<UUID> servicosSolicitados);
    DadosServicoDaOS adicionarServicoSolicitado(UUID ordemId, UUID servicoId);
    void iniciarDiagnostico(UUID ordemId);
    void iniciarDiagnosticoAdicional(UUID ordemId);
    DadosServicoDaOS adicionarServicoAdicional(UUID ordemId, UUID servicoId);
    DadosOrcamentoDaOS enviarOrcamento(UUID ordemId);
    void aprovarOrcamento(UUID ordemId);
    void reprovarOrcamento(UUID ordemId);
    void finalizarPeloAtendente(UUID ordemId);
    void aprovarServicoAdicional(UUID ordemId, UUID servicoDaOsId);
    void recusarServicoAdicional(UUID ordemId, UUID servicoDaOsId);
    void iniciarExecucao(UUID ordemId);
    void iniciarExecucaoServico(UUID ordemId, UUID servicoDaOsId);
    void registrarConsumoItem(UUID ordemId, UUID servicoDaOsId, UUID itemDoServicoId);
    void concluirServico(UUID ordemId, UUID servicoDaOsId);
    void finalizarExecucao(UUID ordemId);
    void registrarEntrega(UUID ordemId, UUID numeroOrdem, UUID clienteIdentificado);
}
