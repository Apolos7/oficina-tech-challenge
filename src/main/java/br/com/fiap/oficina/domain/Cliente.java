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
    private String email;
    private String telefone;
    private final Map<UUID, Veiculo> veiculos = new LinkedHashMap<>();

    public Cliente(String nome, String documento, String email, String telefone) {
        this.id = UUID.randomUUID();
        if (!ValidacaoCpfCnpj.cpfValido(documento) && !ValidacaoCpfCnpj.cnpjValido(documento)) {
            throw new IllegalArgumentException("CPF ou CNPJ inválido");
        }
        this.documento = ValidacaoCpfCnpj.normalizarParaBusca(documento);
        atualizarNome(nome);
        atualizarContato(email, telefone);
    }

    public String nome() { return nome; }

    public UUID id() { return id; }

    public String documento() { return documento; }

    public String email() { return email; }

    public String telefone() { return telefone; }

    public void atualizarContato(String email, String telefone) {
        if (!emailValido(email)) {
            throw new IllegalArgumentException("E-mail inválido");
        }
        if (telefone != null && !telefone.matches("[0-9]{10,11}")) {
            throw new IllegalArgumentException("Telefone deve conter 10 ou 11 dígitos");
        }
        this.email = email;
        this.telefone = telefone;
    }

    private static boolean emailValido(String email) {
        if (email == null || email.length() > 254) return false;
        String[] partes = email.split("@", -1);
        if (partes.length != 2 || partes[0].length() > 64) return false;
        String local = "[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+";
        String rotulo = "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?";
        return partes[0].matches(local + "(?:\\." + local + ")*")
                && partes[1].matches(rotulo + "(?:\\." + rotulo + ")+");
    }

    public List<Veiculo> veiculos() { return List.copyOf(veiculos.values()); }

    public boolean possuiVeiculo(UUID veiculoId) {
        return veiculos.containsKey(veiculoId);
    }

    public boolean possuiVeiculos() { return !veiculos.isEmpty(); }

    public void atualizarNome(String nome) {
        if (nome == null || nome.isBlank() || nome.length() > 255) {
            throw new IllegalArgumentException("Nome deve ter entre 1 e 255 caracteres");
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
