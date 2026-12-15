package br.com.fiap.oficina.adapter.out.persistence;

import jakarta.persistence.*;
import org.hibernate.envers.Audited;
import java.util.UUID;
import java.math.BigDecimal;

@Entity
@Table(name = "pedido_compra")
@Audited
class PedidoCompraAuditoriaJpa {
    @Id
    @Column(name = "id")
    UUID id;

    @Column(name = "item_estoque_id")
    UUID itemEstoqueId;

    @Column(name = "item_do_servico_id")
    UUID itemDoServicoId;

    @Column(name = "quantidade")
    int quantidade;

    @Column(name = "status")
    String status;

    protected PedidoCompraAuditoriaJpa() { }
}
