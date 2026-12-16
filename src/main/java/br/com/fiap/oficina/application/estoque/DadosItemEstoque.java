package br.com.fiap.oficina.application.estoque;

import br.com.fiap.oficina.domain.ItemEstoque;

import java.util.UUID;

public record DadosItemEstoque(UUID id, String descricao, ItemEstoque.Tipo tipo, int quantidadeDisponivel) { }
