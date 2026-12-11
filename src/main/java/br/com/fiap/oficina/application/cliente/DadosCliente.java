package br.com.fiap.oficina.application.cliente;

import java.util.UUID;

public record DadosCliente(UUID id, String nome, String documento, String email, String telefone) { }
