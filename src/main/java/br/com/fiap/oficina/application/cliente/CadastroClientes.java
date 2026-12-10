package br.com.fiap.oficina.application.cliente;

import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.application.port.in.GestaoClientes;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;

import java.util.Optional;

public final class CadastroClientes implements GestaoClientes {
    private final RepositorioClientes repositorio;

    public CadastroClientes(RepositorioClientes repositorio) {
        this.repositorio = repositorio;
    }

    public DadosCliente cadastrar(String nome, String documento, String email, String telefone) {
        String chave = normalizarDocumento(documento);
        if (repositorio.buscarPorDocumento(chave).isPresent()) {
            throw new DocumentoJaCadastradoException();
        }
        Cliente cliente = new Cliente(nome, documento, email, telefone);
        DadosCliente dados = new DadosCliente(cliente.id(), cliente.nome(), cliente.documento(),
                cliente.email(), cliente.telefone());
        if (!repositorio.inserir(dados)) {
            throw new DocumentoJaCadastradoException();
        }
        return dados;
    }

    public Optional<DadosCliente> consultar(String documento) {
        return repositorio.buscarPorDocumento(normalizarDocumento(documento));
    }

    private static String normalizarDocumento(String documento) {
        if (documento == null) return "";
        if (documento.matches("[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2}")
                || documento.matches("[0-9]{2}\\.[0-9]{3}\\.[0-9]{3}/[0-9]{4}-[0-9]{2}")) {
            return documento.replace(".", "").replace("/", "").replace("-", "");
        }
        return documento;
    }
}
