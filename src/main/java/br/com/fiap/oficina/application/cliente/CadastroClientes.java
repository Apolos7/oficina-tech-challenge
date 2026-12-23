package br.com.fiap.oficina.application.cliente;

import br.com.fiap.oficina.domain.Cliente;
import br.com.fiap.oficina.domain.ValidacaoCpfCnpj;
import br.com.fiap.oficina.application.port.in.GestaoClientes;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import br.com.fiap.oficina.application.port.out.RepositorioClientes;
import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.application.TransacaoDeLeitura;

import java.util.Optional;
import java.util.UUID;

public final class CadastroClientes implements GestaoClientes {
    private final RepositorioClientes repositorio;
    private final GestaoContas contas;

    public CadastroClientes(RepositorioClientes repositorio, GestaoContas contas) {
        this.repositorio = repositorio;
        this.contas = contas;
    }

    @TransacaoDeEscrita
    public DadosCliente cadastrar(String nome, String documento, String email, String telefone,
                                  String nomeUsuario, String senhaInicial) {
        String chave = ValidacaoCpfCnpj.normalizarParaBusca(documento);
        if (repositorio.buscarPorDocumento(chave).isPresent()) {
            throw new DocumentoJaCadastradoException();
        }
        Cliente cliente = new Cliente(nome, documento, email, telefone);
        DadosCliente dados = new DadosCliente(cliente.id(), cliente.nome(), cliente.documento(),
                cliente.email(), cliente.telefone());
        if (!repositorio.inserir(cliente)) {
            throw new DocumentoJaCadastradoException();
        }
        contas.criarParaCliente(nomeUsuario, senhaInicial, cliente.id());
        return dados;
    }

    @TransacaoDeLeitura
    public Optional<DadosCliente> consultar(String documento) {
        return repositorio.buscarPorDocumento(ValidacaoCpfCnpj.normalizarParaBusca(documento));
    }

    @TransacaoDeEscrita
    public DadosCliente atualizar(UUID id, String nome, String email, String telefone) {
        Cliente cliente = repositorio.buscarPorId(id).orElseThrow(ClienteNaoEncontradoException::new);
        cliente.atualizarDados(nome, email, telefone);
        if (!repositorio.atualizar(cliente)) {
            throw new ClienteNaoEncontradoException();
        }
        return new DadosCliente(cliente.id(), cliente.nome(), cliente.documento(), cliente.email(), cliente.telefone());
    }

    @Override
    @TransacaoDeEscrita
    public void excluir(UUID id) {
        Cliente cliente = repositorio.buscarPorId(id).orElseThrow(ClienteNaoEncontradoException::new);
        try {
            cliente.validarExclusao();
        } catch (IllegalStateException erro) {
            throw new CadastroVinculadoException();
        }
        if (!repositorio.excluir(id)) throw new ClienteNaoEncontradoException();
    }
}
