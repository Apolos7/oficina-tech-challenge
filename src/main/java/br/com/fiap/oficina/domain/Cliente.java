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
        this(UUID.randomUUID(), nome, documento, email, telefone);
    }

    private Cliente(UUID id, String nome, String documento, String email, String telefone) {
        this.id = java.util.Objects.requireNonNull(id, "ID é obrigatório");
        if (!ValidacaoCpfCnpj.cpfValido(documento) && !ValidacaoCpfCnpj.cnpjValido(documento)) {
            throw new IllegalArgumentException("CPF ou CNPJ inválido");
        }
        this.documento = ValidacaoCpfCnpj.normalizarParaBusca(documento);
        atualizarNome(nome);
        atualizarContato(email, telefone);
    }

    public static Cliente reconstituir(UUID id, String nome, String documento, String email, String telefone,
                                      List<DadosVeiculo> veiculos) {
        Cliente cliente = new Cliente(id, nome, documento, email, telefone);
        for (DadosVeiculo dados : veiculos) {
            Veiculo veiculo = new Veiculo(dados.id(), dados.placa(), dados.marca(), dados.modelo(), dados.ano());
            cliente.verificarPlacaDisponivel(veiculo.placa(), null);
            if (cliente.veiculos.putIfAbsent(veiculo.id(), veiculo) != null) {
                throw new IllegalArgumentException("ID de veículo duplicado");
            }
        }
        return cliente;
    }

    public record DadosVeiculo(UUID id, String placa, String marca, String modelo, int ano) { }

    public String nome() { return nome; }

    public UUID id() { return id; }

    public String documento() { return documento; }

    public String email() { return email; }

    public String telefone() { return telefone; }

    public void atualizarContato(String email, String telefone) {
        if (!emailValido(email)) {
            throw new IllegalArgumentException("E-mail inválido");
        }
        if (telefone != null && !telefone.matches("[0-9]{11}")) {
            throw new IllegalArgumentException("Telefone deve conter 11 dígitos");
        }
        this.email = email;
        this.telefone = telefone;
    }

    public void atualizarDados(String nome, String email, String telefone) {
        Cliente atualizado = copiar();
        atualizado.atualizarNome(nome);
        atualizado.atualizarContato(email, telefone);
        this.nome = atualizado.nome;
        this.email = atualizado.email;
        this.telefone = atualizado.telefone;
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

    public void validarExclusao() {
        if (possuiVeiculos()) throw new IllegalStateException("Cliente possui veículos vinculados");
    }

    public ExclusaoVeiculo prepararExclusaoVeiculo(UUID veiculoId) {
        if (!possuiVeiculo(veiculoId)) throw new IllegalArgumentException("Veículo não vinculado ao cliente");
        return new ExclusaoVeiculo(id, veiculoId);
    }

    public static final class ExclusaoVeiculo {
        private final UUID clienteId;
        private final UUID veiculoId;

        private ExclusaoVeiculo(UUID clienteId, UUID veiculoId) {
            this.clienteId = clienteId;
            this.veiculoId = veiculoId;
        }

        public UUID clienteId() { return clienteId; }
        public UUID veiculoId() { return veiculoId; }
    }

    public boolean possuiPlaca(String placa) {
        return veiculos.values().stream().anyMatch(veiculo -> veiculo.placa().equals(placa));
    }

    public boolean possuiPlacaEmOutroVeiculo(String placa, UUID veiculoId) {
        return veiculos.values().stream()
                .anyMatch(veiculo -> veiculo.placa().equals(placa) && !veiculo.id().equals(veiculoId));
    }

    public InclusaoVeiculo prepararInclusaoVeiculo(String placa, String marca, String modelo, int ano) {
        Cliente copia = copiar();
        Veiculo veiculo = copia.incluirVeiculo(placa, marca, modelo, ano);
        return new InclusaoVeiculo(id, veiculo);
    }

    public static final class InclusaoVeiculo {
        private final UUID clienteId;
        private final Veiculo veiculo;

        private InclusaoVeiculo(UUID clienteId, Veiculo veiculo) {
            this.clienteId = clienteId;
            this.veiculo = veiculo;
        }

        public UUID clienteId() { return clienteId; }
        public Veiculo veiculo() { return veiculo; }
    }

    private Cliente copiar() {
        Cliente copia = new Cliente(id, nome, documento, email, telefone);
        copia.veiculos.putAll(veiculos);
        return copia;
    }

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

    public Veiculo atualizarVeiculo(UUID id, String placa, String marca, String modelo, int ano) {
        if (!veiculos.containsKey(id)) {
            throw new IllegalArgumentException("Veículo não vinculado ao cliente");
        }
        Veiculo atualizado = new Veiculo(id, placa, marca, modelo, ano);
        verificarPlacaDisponivel(placa, id);
        veiculos.put(id, atualizado);
        return atualizado;
    }

    private void verificarPlacaDisponivel(String placa, UUID id) {
        if (veiculos.values().stream().anyMatch(v -> v.placa().equals(placa) && !v.id().equals(id))) {
            throw new IllegalArgumentException("Placa já vinculada ao cliente");
        }
    }
}
