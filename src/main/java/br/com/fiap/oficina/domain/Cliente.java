package br.com.fiap.oficina.domain;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Raiz responsável pelos dados do cliente e seus veículos. */
public final class Cliente {
    private String nome;
    private final UUID id;
    private final String documento;
    private final Map<UUID, Veiculo> veiculos = new LinkedHashMap<>();

    public Cliente(String nome, String documento) {
        this.id = UUID.randomUUID();
        if (!ValidacaoCpfCnpj.cpfValido(documento) && !ValidacaoCpfCnpj.cnpjValido(documento)) {
            throw new IllegalArgumentException("CPF ou CNPJ inválido");
        }
        this.documento = documento.replace(".", "").replace("/", "").replace("-", "");
        atualizarNome(nome);
    }

    public String nome() { return nome; }

    public UUID id() { return id; }

    public String documento() { return documento; }

    public List<Veiculo> veiculos() { return List.copyOf(veiculos.values()); }

    public boolean possuiVeiculo(UUID veiculoId) {
        return veiculos.containsKey(veiculoId);
    }

    public void atualizarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("Nome é obrigatório");
        }
        this.nome = nome;
    }

    public Veiculo incluirVeiculo(String placa, String marca, String modelo, int ano) {
        Veiculo veiculo = new Veiculo(UUID.randomUUID(), placa, marca, modelo, ano);
        verificarPlacaDisponivel(placa, null);
        veiculos.put(veiculo.id(), veiculo);
        return veiculo;
    }

    public void atualizarVeiculo(UUID id, String placa, String marca, String modelo, int ano) {
        if (!veiculos.containsKey(id)) {
            throw new IllegalArgumentException("Veículo não vinculado ao cliente");
        }
        Veiculo atualizado = new Veiculo(id, placa, marca, modelo, ano);
        verificarPlacaDisponivel(placa, id);
        veiculos.put(id, atualizado);
    }

    private void verificarPlacaDisponivel(String placa, UUID id) {
        if (veiculos.values().stream().anyMatch(v -> v.placa().equals(placa) && !v.id().equals(id))) {
            throw new IllegalArgumentException("Placa já vinculada ao cliente");
        }
    }
}
