package br.com.fiap.oficina.domain;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Raiz responsável pelos dados do cliente e seus veículos. */
public final class Cliente {
    private String nome;
    private final String documento;
    private final Map<String, Veiculo> veiculos = new LinkedHashMap<>();

    public Cliente(String nome, String documento) {
        if (!ValidacaoCpfCnpj.cpfValido(documento) && !ValidacaoCpfCnpj.cnpjValido(documento)) {
            throw new IllegalArgumentException("CPF ou CNPJ inválido");
        }
        this.documento = documento.replace(".", "").replace("/", "").replace("-", "");
        atualizarNome(nome);
    }

    public String nome() { return nome; }

    public String documento() { return documento; }

    public List<Veiculo> veiculos() { return List.copyOf(veiculos.values()); }

    public void atualizarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("Nome é obrigatório");
        }
        this.nome = nome;
    }

    public void incluirVeiculo(String placa, String marca, String modelo, int ano) {
        Veiculo veiculo = new Veiculo(placa, marca, modelo, ano);
        if (veiculos.putIfAbsent(placa, veiculo) != null) {
            throw new IllegalArgumentException("Veículo já vinculado ao cliente");
        }
    }

    public void atualizarVeiculo(String placa, String marca, String modelo, int ano) {
        if (!veiculos.containsKey(placa)) {
            throw new IllegalArgumentException("Veículo não vinculado ao cliente");
        }
        veiculos.put(placa, new Veiculo(placa, marca, modelo, ano));
    }
}
