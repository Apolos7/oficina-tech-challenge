package br.com.fiap.oficina.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.envers.Audited;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "servico")
@Audited
class ServicoJpa {
    @Id
    UUID id;

    @Column(nullable = false)
    String descricao;

    @Column(nullable = false)
    BigDecimal preco;

    protected ServicoJpa() { }

    ServicoJpa(UUID id, String descricao, BigDecimal preco) {
        this.id = id;
        this.descricao = descricao;
        this.preco = preco;
    }
}
