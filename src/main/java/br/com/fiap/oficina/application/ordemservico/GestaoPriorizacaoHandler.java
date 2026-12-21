package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.application.TransacaoDeLeitura;
import br.com.fiap.oficina.application.port.in.GestaoPriorizacao;
import br.com.fiap.oficina.application.port.out.RepositorioOrdensDeServico;
import br.com.fiap.oficina.application.port.out.RepositorioPriorizacao;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public final class GestaoPriorizacaoHandler implements GestaoPriorizacao {
    private final RepositorioPriorizacao fila;
    private final RepositorioOrdensDeServico ordens;

    public GestaoPriorizacaoHandler(RepositorioPriorizacao fila, RepositorioOrdensDeServico ordens) {
        this.fila = fila;
        this.ordens = ordens;
    }

    @Override
    @TransacaoDeLeitura
    public FilaPriorizacao consultar() { return fila.consultar(); }

    @Override
    @TransacaoDeEscrita
    public FilaPriorizacao substituir(long versao, List<UUID> ids) {
        if (ids == null || ids.stream().anyMatch(id -> id == null) || new HashSet<>(ids).size() != ids.size()) {
            throw new IllegalArgumentException("Informe uma lista de ordens sem identificadores nulos ou duplicados");
        }
        if (fila.bloquear() != versao) throw new IllegalStateException("A fila foi alterada; consulte a versão atual");
        for (UUID id : ids.stream().sorted().toList()) {
            var ordem = ordens.buscarPorId(id).orElseThrow(() -> new IllegalArgumentException("Ordem de Serviço não encontrada"));
            if (!ordem.podeIniciarExecucao()) throw new IllegalStateException("Ordem não está apta a iniciar execução");
        }
        fila.substituir(ids);
        return fila.consultar();
    }
}
