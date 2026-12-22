package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.application.ordemservico.ReferenciaPedidoDeCompra;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.PedidoDeCompra;
import br.com.fiap.oficina.domain.PendenciaDeEstoque;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class RepositorioItensEstoquePostgresql implements RepositorioItensEstoque {
    private final JdbcTemplate jdbc;

    public RepositorioItensEstoquePostgresql(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ItemEstoque> buscarPorId(UUID id) {
        return buscar(id, false);
    }

    @Override
    public Optional<ItemEstoque> buscarParaAtualizacao(UUID id) {
        return buscar(id, true);
    }

    @Override
    public List<ItemEstoque> listar() {
        return jdbc.query("SELECT id FROM item_estoque ORDER BY descricao, id",
                (rs, row) -> rs.getObject("id", UUID.class)).stream()
                .map(id -> buscar(id, false).orElseThrow())
                .toList();
    }

    private Optional<ItemEstoque> buscar(UUID id, boolean bloquear) {
        String consulta = "SELECT id, descricao, tipo, quantidade_disponivel FROM item_estoque WHERE id = ?"
                + (bloquear ? " FOR UPDATE" : "");
        return jdbc.query(consulta,
                (rs, row) -> {
                    List<PendenciaDeEstoque> pendencias = jdbc.query("SELECT item_do_servico_id, quantidade "
                                    + "FROM pendencia_estoque WHERE item_estoque_id = ?",
                            (pendencia, pendenciaRow) -> new PendenciaDeEstoque(
                                    pendencia.getObject("item_do_servico_id", UUID.class),
                                    pendencia.getInt("quantidade")), id);
                    List<PedidoDeCompra> pedidos = jdbc.query("SELECT id, item_do_servico_id, quantidade, status "
                                    + "FROM pedido_compra WHERE item_estoque_id = ? ORDER BY id",
                            (pedido, pedidoRow) -> PedidoDeCompra.restaurar(pedido.getObject("id", UUID.class),
                                    pedido.getObject("item_do_servico_id", UUID.class), pedido.getInt("quantidade"),
                                    PedidoDeCompra.Status.valueOf(pedido.getString("status"))), id);
                    return ItemEstoque.restaurar(rs.getObject("id", UUID.class), rs.getString("descricao"),
                            ItemEstoque.Tipo.valueOf(rs.getString("tipo")), rs.getInt("quantidade_disponivel"),
                            pendencias, pedidos);
                }, id).stream().findFirst();
    }

    @Override
    public Optional<ReferenciaPedidoDeCompra> buscarReferenciaDoPedido(UUID pedidoDeCompraId) {
        return jdbc.query("SELECT item_estoque_id, item_do_servico_id FROM pedido_compra WHERE id = ?",
                (rs, row) -> new ReferenciaPedidoDeCompra(rs.getObject("item_estoque_id", UUID.class),
                        rs.getObject("item_do_servico_id", UUID.class)), pedidoDeCompraId).stream().findFirst();
    }

    @Override
    public void salvar(ItemEstoque itemEstoque) {
        int atualizada = jdbc.update("UPDATE item_estoque SET descricao = ?, tipo = ?, quantidade_disponivel = ?, "
                        + "versao = versao + 1 WHERE id = ?", itemEstoque.descricao(), itemEstoque.tipo().name(),
                itemEstoque.quantidadeDisponivel(), itemEstoque.id());
        if (atualizada == 0) jdbc.update("INSERT INTO item_estoque (id, descricao, tipo, quantidade_disponivel) "
                        + "VALUES (?, ?, ?, ?)", itemEstoque.id(), itemEstoque.descricao(), itemEstoque.tipo().name(),
                itemEstoque.quantidadeDisponivel());

        jdbc.update("DELETE FROM pendencia_estoque WHERE item_estoque_id = ?", itemEstoque.id());
        itemEstoque.pendencias().forEach(pendencia -> jdbc.update(
                "INSERT INTO pendencia_estoque (item_estoque_id, item_do_servico_id, quantidade) VALUES (?, ?, ?)",
                itemEstoque.id(), pendencia.itemDoServicoId(), pendencia.quantidade()));
        for (PedidoDeCompra pedido : itemEstoque.pedidosDeCompra()) salvarPedido(itemEstoque.id(), pedido);
    }

    @Override
    public boolean excluir(UUID id) {
        return jdbc.update("DELETE FROM item_estoque WHERE id = ? AND NOT EXISTS "
                + "(SELECT 1 FROM item_do_servico WHERE item_estoque_id = ?)", id, id) == 1;
    }

    private void salvarPedido(UUID itemEstoqueId, PedidoDeCompra pedido) {
        int atualizada = jdbc.update("UPDATE pedido_compra SET item_estoque_id = ?, item_do_servico_id = ?, "
                        + "quantidade = ?, status = ? WHERE id = ?", itemEstoqueId, pedido.itemDoServicoId(),
                pedido.quantidade(), pedido.status().name(), pedido.id());
        if (atualizada == 0) jdbc.update("INSERT INTO pedido_compra (id, item_estoque_id, item_do_servico_id, "
                        + "quantidade, status) VALUES (?, ?, ?, ?, ?)", pedido.id(), itemEstoqueId,
                pedido.itemDoServicoId(), pedido.quantidade(), pedido.status().name());
    }
}
