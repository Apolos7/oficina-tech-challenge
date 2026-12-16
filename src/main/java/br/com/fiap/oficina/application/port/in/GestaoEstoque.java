package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.estoque.DadosItemEstoque;
import br.com.fiap.oficina.domain.ItemEstoque;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GestaoEstoque {
    DadosItemEstoque cadastrar(String descricao, ItemEstoque.Tipo tipo, int quantidadeInicial);
    Optional<DadosItemEstoque> consultar(UUID id);
    List<DadosItemEstoque> listar();
    DadosItemEstoque atualizarDescricao(UUID id, String descricao);
    DadosItemEstoque registrarEntrada(UUID id, int quantidade);
    void excluir(UUID id);
}
