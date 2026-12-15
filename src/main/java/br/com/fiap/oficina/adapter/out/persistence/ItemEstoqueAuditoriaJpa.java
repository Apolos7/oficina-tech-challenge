package br.com.fiap.oficina.adapter.out.persistence;

import jakarta.persistence.*;
import org.hibernate.envers.Audited;
import java.util.UUID;
import java.math.BigDecimal;

@Entity
@Table(name = "item_estoque")
@Audited
class ItemEstoqueAuditoriaJpa {
    @Version
    @Column(name = "versao")
    long versao;
    @Id
    @Column(name = "id")
    UUID id;

    @Column(name = "descricao")
    String descricao;

    @Column(name = "tipo")
    String tipo;

    @Column(name = "quantidade_disponivel")
    int quantidadeDisponivel;

    protected ItemEstoqueAuditoriaJpa() { }
}
