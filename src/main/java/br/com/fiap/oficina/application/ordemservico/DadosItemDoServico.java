package br.com.fiap.oficina.application.ordemservico;

import br.com.fiap.oficina.domain.ItemDoServico;

import java.util.UUID;

public record DadosItemDoServico(UUID id, UUID itemEstoqueId, int quantidade, ItemDoServico.Status status) { }
