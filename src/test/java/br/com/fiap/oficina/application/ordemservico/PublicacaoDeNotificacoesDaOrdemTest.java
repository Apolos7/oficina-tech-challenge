package br.com.fiap.oficina.application.ordemservico;

import java.time.Instant;

import br.com.fiap.oficina.application.notificacao.EventoNotificacaoDaOS;
import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.domain.OrdemDeServico;
import br.com.fiap.oficina.domain.ServicoDaOS;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicacaoDeNotificacoesDaOrdemTest {
    private final List<EventoNotificacaoDaOS> eventos = new ArrayList<>();
    private int numeroPlaca;
    private final PublicacaoDeNotificacoesDaOrdem notificacoes =
            new PublicacaoDeNotificacoesDaOrdem((clienteId, evento) -> eventos.add(evento));

    @Test
    void reconheceMudancasDaOrdemDosServicosEFormasDeEncerramento() {
        Cliente cliente = cliente();
        OrdemDeServico ordem = ordem(cliente, "Reparo");
        notificacoes.registrarAlteracoes(ordem, null);
        UUID servicoId = ordem.servicos().getFirst().id();

        alterar(ordem, OrdemDeServico::iniciarDiagnostico);
        alterar(ordem, OrdemDeServico::gerarOrcamento);
        alterar(ordem, OrdemDeServico::aprovarOrcamento);
        alterar(ordem, OrdemDeServico::iniciarExecucao);
        alterar(ordem, atual -> atual.iniciarExecucaoServico(servicoId, Instant.now()));
        alterar(ordem, atual -> atual.concluirServico(servicoId, Instant.now()));
        alterar(ordem, OrdemDeServico::finalizarExecucao);
        alterar(ordem, atual -> atual.registrarEntrega(atual.id(), cliente.id()));

        assertTrue(eventos.stream().anyMatch(evento -> evento.tipo() == EventoNotificacaoDaOS.Tipo.STATUS_DA_ORDEM_ALTERADO
                && evento.statusOrdem() == OrdemDeServico.Status.RECEBIDA));
        assertTrue(eventos.stream().anyMatch(evento -> evento.tipo() == EventoNotificacaoDaOS.Tipo.SERVICO_DA_ORDEM_INCLUIDO
                && servicoId.equals(evento.servicoDaOsId())));
        assertTrue(eventos.stream().anyMatch(evento -> evento.tipo() == EventoNotificacaoDaOS.Tipo.DECISAO_ORCAMENTARIA_DO_SERVICO
                && evento.situacaoOrcamentaria().name().equals("APROVADO")));
        assertTrue(eventos.stream().anyMatch(evento -> evento.tipo() == EventoNotificacaoDaOS.Tipo.EXECUCAO_DO_SERVICO_INICIADA));
        assertTrue(eventos.stream().anyMatch(evento -> evento.tipo() == EventoNotificacaoDaOS.Tipo.EXECUCAO_DO_SERVICO_CONCLUIDA));
        assertTrue(eventos.stream().anyMatch(evento -> evento.tipo() == EventoNotificacaoDaOS.Tipo.STATUS_DA_ORDEM_ALTERADO
                && evento.statusOrdem() == OrdemDeServico.Status.FINALIZADA
                && evento.formaEncerramento() == OrdemDeServico.FormaEncerramento.CONCLUSAO_SERVICOS));
        assertTrue(eventos.stream().anyMatch(evento -> evento.tipo() == EventoNotificacaoDaOS.Tipo.STATUS_DA_ORDEM_ALTERADO
                && evento.statusOrdem() == OrdemDeServico.Status.ENTREGUE));
    }

    @Test
    void notificaDecisaoDeServicoAdicionalMesmoQuandoAOrdemSegueAguardandoOutrasDecisoes() {
        Cliente cliente = cliente();
        OrdemDeServico ordem = ordem(cliente, "Reparo");
        ordem.adicionarServico(UUID.randomUUID(), "Freios", new BigDecimal("80.00"));
        alterar(ordem, OrdemDeServico::iniciarDiagnostico);
        alterar(ordem, OrdemDeServico::gerarOrcamento);
        alterar(ordem, OrdemDeServico::aprovarOrcamento);
        alterar(ordem, OrdemDeServico::iniciarExecucao);
        alterar(ordem, OrdemDeServico::iniciarDiagnosticoAdicional);
        PublicacaoDeNotificacoesDaOrdem.EstadoAnterior anterior = notificacoes.capturar(ordem);
        ServicoDaOS adicional = ordem.adicionarServicoAdicional(UUID.randomUUID(), "Suspensão", new BigDecimal("95.00"));
        ordem.adicionarServicoAdicional(UUID.randomUUID(), "Alinhamento", new BigDecimal("45.00"));
        notificacoes.registrarAlteracoes(ordem, anterior);
        alterar(ordem, OrdemDeServico::gerarOrcamento);
        alterar(ordem, atual -> atual.recusarServicoAdicional(adicional.id()));

        EventoNotificacaoDaOS evento = eventos.stream()
                .filter(item -> item.tipo() == EventoNotificacaoDaOS.Tipo.DECISAO_ORCAMENTARIA_DO_SERVICO)
                .filter(item -> adicional.id().equals(item.servicoDaOsId()))
                .findFirst().orElseThrow();
        assertEquals(OrdemDeServico.Status.AGUARDANDO_APROVACAO, evento.statusOrdem());
        assertEquals("RECUSADO", evento.situacaoOrcamentaria().name());
    }

    @Test
    void incluiFormaDeEncerramentoPorReprovacaoEPorAtendente() {
        Cliente cliente = cliente();
        OrdemDeServico reprovada = ordem(cliente, "Reparo");
        alterar(reprovada, OrdemDeServico::iniciarDiagnostico);
        alterar(reprovada, OrdemDeServico::gerarOrcamento);
        alterar(reprovada, OrdemDeServico::reprovarOrcamento);
        OrdemDeServico encerrada = ordem(cliente, "Revisão");
        alterar(encerrada, OrdemDeServico::iniciarDiagnostico);
        alterar(encerrada, OrdemDeServico::gerarOrcamento);
        alterar(encerrada, OrdemDeServico::finalizarPeloAtendente);

        assertTrue(eventos.stream().anyMatch(evento -> evento.ordemId().equals(reprovada.id())
                && evento.statusOrdem() == OrdemDeServico.Status.FINALIZADA
                && evento.formaEncerramento() == OrdemDeServico.FormaEncerramento.REPROVACAO_ORCAMENTO_INICIAL));
        assertTrue(eventos.stream().anyMatch(evento -> evento.ordemId().equals(encerrada.id())
                && evento.statusOrdem() == OrdemDeServico.Status.FINALIZADA
                && evento.formaEncerramento() == OrdemDeServico.FormaEncerramento.ENCERRAMENTO_ATENDENTE));
    }

    private Cliente cliente() {
        return new Cliente("Ana", "52998224725", "ana@example.com", null);
    }

    private OrdemDeServico ordem(Cliente cliente, String descricao) {
        String placa = "ABC" + String.format("%04d", ++numeroPlaca);
        UUID veiculoId = cliente.incluirVeiculo(placa, "Fiat", "Uno", 2020).id();
        OrdemDeServico ordem = OrdemDeServico.receber(cliente, veiculoId);
        ordem.adicionarServico(UUID.randomUUID(), descricao, new BigDecimal("100.00"));
        return ordem;
    }

    private void alterar(OrdemDeServico ordem, java.util.function.Consumer<OrdemDeServico> operacao) {
        PublicacaoDeNotificacoesDaOrdem.EstadoAnterior anterior = notificacoes.capturar(ordem);
        operacao.accept(ordem);
        notificacoes.registrarAlteracoes(ordem, anterior);
    }
}
