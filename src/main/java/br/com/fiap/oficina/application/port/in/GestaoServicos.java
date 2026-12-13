package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.servico.DadosServico;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GestaoServicos {
    DadosServico cadastrar(String descricao, BigDecimal preco);
    Optional<DadosServico> consultar(UUID id);
    List<DadosServico> listar();
    DadosServico atualizar(UUID id, String descricao, BigDecimal preco);
    void excluir(UUID id);
}
