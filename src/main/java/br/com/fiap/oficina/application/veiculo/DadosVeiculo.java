package br.com.fiap.oficina.application.veiculo;

import java.util.UUID;

public record DadosVeiculo(UUID id, UUID clienteId, String placa, String marca, String modelo, int ano) { }
