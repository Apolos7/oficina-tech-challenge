package br.com.fiap.oficina.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.envers.Audited;
import java.util.UUID;

@Entity
@Table(name = "pendencia_estoque")
@Audited
class PendenciaEstoqueJpa {
    @Id @Column(name = "item_do_servico_id") UUID itemDoServicoId;
    @Column(name = "item_estoque_id") UUID itemEstoqueId;
    @Column(name = "quantidade") int quantidade;
    protected PendenciaEstoqueJpa() { }
}
