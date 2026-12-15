package br.com.fiap.oficina.application.port.out;

import br.com.fiap.oficina.domain.ItemEstoque;

import java.util.Optional;
import java.util.UUID;

public interface RepositorioItensEstoque {
    Optional<ItemEstoque> buscarPorId(UUID id);
    void salvar(ItemEstoque itemEstoque);
}
