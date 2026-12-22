package br.com.fiap.oficina.application.estoque;

import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.application.TransacaoDeLeitura;
import br.com.fiap.oficina.application.port.in.GestaoEstoque;
import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.domain.ItemEstoque;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class GerenciamentoEstoque implements GestaoEstoque {
    private final RepositorioItensEstoque repositorio;

    public GerenciamentoEstoque(RepositorioItensEstoque repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    @TransacaoDeEscrita
    public DadosItemEstoque cadastrar(String descricao, ItemEstoque.Tipo tipo, int quantidadeInicial) {
        if (quantidadeInicial < 0) throw new IllegalArgumentException("Quantidade inicial não pode ser negativa");
        ItemEstoque item = new ItemEstoque(descricao, tipo);
        if (quantidadeInicial > 0) item.registrarEntrada(quantidadeInicial);
        repositorio.salvar(item);
        return dados(item);
    }

    @Override
    @TransacaoDeLeitura
    public Optional<DadosItemEstoque> consultar(UUID id) {
        return repositorio.buscarPorId(id).map(GerenciamentoEstoque::dados);
    }

    @Override
    @TransacaoDeLeitura
    public List<DadosItemEstoque> listar() {
        return repositorio.listar().stream().map(GerenciamentoEstoque::dados).toList();
    }

    @Override
    @TransacaoDeEscrita
    public DadosItemEstoque atualizarDescricao(UUID id, String descricao) {
        ItemEstoque item = item(id);
        item.atualizarDescricao(descricao);
        repositorio.salvar(item);
        return dados(item);
    }

    @Override
    @TransacaoDeEscrita
    public DadosItemEstoque registrarEntrada(UUID id, int quantidade) {
        ItemEstoque item = item(id);
        item.registrarEntrada(quantidade);
        repositorio.salvar(item);
        return dados(item);
    }

    @Override
    @TransacaoDeEscrita
    public void excluir(UUID id) {
        ItemEstoque item = item(id);
        if (!item.podeSerExcluido() || !repositorio.excluir(id)) {
            throw new ItemEstoqueVinculadoException();
        }
    }

    private ItemEstoque item(UUID id) {
        return repositorio.buscarParaAtualizacao(id).orElseThrow(ItemEstoqueNaoEncontradoException::new);
    }

    private static DadosItemEstoque dados(ItemEstoque item) {
        return new DadosItemEstoque(item.id(), item.descricao(), item.tipo(), item.quantidadeDisponivel());
    }
}
