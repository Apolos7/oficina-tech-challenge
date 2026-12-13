package br.com.fiap.oficina.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class ServicoDaOS {
    private final UUID id;
    private final UUID servicoId;
    private final String descricao;
    private final BigDecimal precoAplicado;
    private final List<ItemDoServico> itens = new ArrayList<>();

    ServicoDaOS(UUID servicoId, String descricao, BigDecimal precoAplicado) {
        this.id = UUID.randomUUID();
        this.servicoId = Objects.requireNonNull(servicoId, "Serviço do catálogo é obrigatório");
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("Descrição é obrigatória");
        }
        this.descricao = descricao;
        this.precoAplicado = Objects.requireNonNull(precoAplicado, "Preço aplicado é obrigatório");
        if (precoAplicado.signum() < 0) {
            throw new IllegalArgumentException("Preço aplicado não pode ser negativo");
        }
    }

    public UUID id() { return id; }
    public UUID servicoId() { return servicoId; }
    public String descricao() { return descricao; }
    public BigDecimal precoAplicado() { return precoAplicado; }
    public List<ItemDoServico> itens() { return List.copyOf(itens); }

    BigDecimal valorTotal() {
        return itens.stream()
                .map(ItemDoServico::valorTotal)
                .reduce(precoAplicado, BigDecimal::add);
    }

    ItemDoServico adicionarItem(UUID itemEstoqueId, int quantidade, BigDecimal precoUnitarioAplicado) {
        ItemDoServico item = new ItemDoServico(itemEstoqueId, quantidade, precoUnitarioAplicado);
        itens.add(item);
        return item;
    }

    void excluirItemPrevisto(UUID itemId) {
        ItemDoServico item = item(itemId);
        if (!item.estaPrevisto()) {
            throw new IllegalStateException("Somente item previsto pode ser excluído");
        }
        itens.remove(item);
    }

    void cancelarItensPrevistos() {
        itens.stream().filter(ItemDoServico::estaPrevisto).forEach(ItemDoServico::cancelar);
    }

    ItemDoServico item(UUID itemId) {
        Objects.requireNonNull(itemId, "Item do serviço é obrigatório");
        return itens.stream()
                .filter(item -> item.id().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Item não pertence ao serviço da OS"));
    }
}
