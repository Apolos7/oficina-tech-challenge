package br.com.fiap.oficina.adapter.out.persistence;

import jakarta.persistence.*;
import org.hibernate.envers.Audited;
import java.util.UUID;
import java.math.BigDecimal;

@Entity
@Table(name = "item_do_servico")
@Audited
class ItemServicoAuditoriaJpa {
    @Id
    @Column(name = "id")
    UUID id;

    @Column(name = "servico_os_id")
    UUID servicoOsId;

    @Column(name = "item_estoque_id")
    UUID itemEstoqueId;

    @Column(name = "quantidade")
    int quantidade;

    @Column(name = "preco_unitario_aplicado")
    BigDecimal precoUnitarioAplicado;

    @Column(name = "status")
    String status;

    protected ItemServicoAuditoriaJpa() { }
}
