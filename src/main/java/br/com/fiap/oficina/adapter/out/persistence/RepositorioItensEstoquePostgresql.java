package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.port.out.RepositorioItensEstoque;
import br.com.fiap.oficina.domain.ItemEstoque;
import br.com.fiap.oficina.domain.PedidoDeCompra;
import br.com.fiap.oficina.domain.PendenciaDeEstoque;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.persistence.EntityManager;
import java.util.Set;
import java.util.stream.Collectors;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class RepositorioItensEstoquePostgresql implements RepositorioItensEstoque {
    private final JdbcTemplate jdbc;
    private final EntityManager entityManager;

    public RepositorioItensEstoquePostgresql(JdbcTemplate jdbc, EntityManager entityManager) {
        this.jdbc = jdbc;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<ItemEstoque> buscarPorId(UUID id) {
        return jdbc.query("SELECT id, descricao, tipo, quantidade_disponivel FROM item_estoque WHERE id = ? FOR UPDATE",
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
    public void salvar(ItemEstoque itemEstoque) {
        ItemEstoqueAuditoriaJpa entidade = entityManager.find(ItemEstoqueAuditoriaJpa.class, itemEstoque.id());
        boolean nova = entidade == null;
        if (nova) {
            entidade = new ItemEstoqueAuditoriaJpa();
            entidade.id = itemEstoque.id();
        }
        entidade.descricao = itemEstoque.descricao();
        entidade.tipo = itemEstoque.tipo().name();
        entidade.quantidadeDisponivel = itemEstoque.quantidadeDisponivel();
        if (nova) entityManager.persist(entidade);
        entityManager.flush();

        Set<UUID> atuais = itemEstoque.pendencias().stream().map(PendenciaDeEstoque::itemDoServicoId).collect(Collectors.toSet());
        List<PendenciaEstoqueJpa> anteriores = entityManager.createQuery(
                "select p from PendenciaEstoqueJpa p where p.itemEstoqueId = :id", PendenciaEstoqueJpa.class)
                .setParameter("id", itemEstoque.id()).getResultList();
        anteriores.stream().filter(p -> !atuais.contains(p.itemDoServicoId)).forEach(entityManager::remove);
        for (PendenciaDeEstoque pendencia : itemEstoque.pendencias()) {
            PendenciaEstoqueJpa registro = entityManager.find(PendenciaEstoqueJpa.class, pendencia.itemDoServicoId());
            boolean novo = registro == null;
            if (novo) {
                registro = new PendenciaEstoqueJpa();
                registro.itemDoServicoId = pendencia.itemDoServicoId();
            }
            registro.itemEstoqueId = itemEstoque.id();
            registro.quantidade = pendencia.quantidade();
            if (novo) entityManager.persist(registro);
        }
        for (PedidoDeCompra pedido : itemEstoque.pedidosDeCompra()) salvarPedido(itemEstoque.id(), pedido);
        entityManager.flush();
    }

    private void salvarPedido(UUID itemEstoqueId, PedidoDeCompra pedido) {
        PedidoCompraAuditoriaJpa registro = entityManager.find(PedidoCompraAuditoriaJpa.class, pedido.id());
        boolean novo = registro == null;
        if (novo) {
            registro = new PedidoCompraAuditoriaJpa();
            registro.id = pedido.id();
        }
        registro.itemEstoqueId = itemEstoqueId;
        registro.itemDoServicoId = pedido.itemDoServicoId();
        registro.quantidade = pedido.quantidade();
        registro.status = pedido.status().name();
        if (novo) entityManager.persist(registro);
    }
}
