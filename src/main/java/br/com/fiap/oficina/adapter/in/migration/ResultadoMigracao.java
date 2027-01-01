package br.com.fiap.oficina.adapter.in.migration;

import java.util.List;

public record ResultadoMigracao(boolean sucesso, int migrationsExecutadas,
                                List<String> versoesExecutadas, String mensagem) { }
