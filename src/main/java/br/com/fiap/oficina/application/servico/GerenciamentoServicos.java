package br.com.fiap.oficina.application.servico;

import br.com.fiap.oficina.application.port.in.GestaoServicos;
import br.com.fiap.oficina.application.port.out.RepositorioServicos;
import br.com.fiap.oficina.application.TransacaoDeEscrita;
import br.com.fiap.oficina.application.TransacaoDeLeitura;
import br.com.fiap.oficina.domain.Servico;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class GerenciamentoServicos implements GestaoServicos {
    private final RepositorioServicos repositorio;

    public GerenciamentoServicos(RepositorioServicos repositorio) {
        this.repositorio = Objects.requireNonNull(repositorio, "Repositório é obrigatório");
    }

    @Override
    @TransacaoDeEscrita
    public DadosServico cadastrar(String descricao, BigDecimal preco) {
        Servico servico = new Servico(descricao, preco);
        if (!repositorio.inserir(servico)) {
            throw new IllegalStateException("Não foi possível cadastrar o serviço");
        }
        return dados(servico);
    }

    @Override
    @TransacaoDeLeitura
    public Optional<DadosServico> consultar(UUID id) {
        return repositorio.buscarPorId(exigirId(id)).map(GerenciamentoServicos::dados);
    }

    @Override
    @TransacaoDeLeitura
    public List<DadosServico> listar() {
        return repositorio.listar().stream().map(GerenciamentoServicos::dados).toList();
    }

    @Override
    @TransacaoDeEscrita
    public DadosServico atualizar(UUID id, String descricao, BigDecimal preco) {
        Servico servico = repositorio.buscarPorId(exigirId(id)).orElseThrow(ServicoNaoEncontradoException::new);
        servico.atualizar(descricao, preco);
        if (!repositorio.atualizar(servico)) {
            throw new ServicoNaoEncontradoException();
        }
        return dados(servico);
    }

    @Override
    @TransacaoDeEscrita
    public void excluir(UUID id) {
        if (!repositorio.excluir(exigirId(id))) {
            throw new ServicoNaoEncontradoException();
        }
    }

    private static UUID exigirId(UUID id) {
        return Objects.requireNonNull(id, "Identificador é obrigatório");
    }

    private static DadosServico dados(Servico servico) {
        return new DadosServico(servico.id(), servico.descricao(), servico.preco());
    }
}
