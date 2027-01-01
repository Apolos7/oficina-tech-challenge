package br.com.fiap.oficina.adapter.in.migration;

import java.time.Instant;
import java.util.List;

public record EstadoMigracoes(boolean pronto, boolean validacaoBemSucedida,
                              List<MigrationItem> migrations, List<String> falhasConhecidas,
                              Instant ultimaOperacao) {
    public record MigrationItem(String versao, String descricao, String estado,
                                boolean aplicada, boolean foraDeOrdem) { }
}
