package br.com.fiap.oficina.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.envers.Audited;

import java.util.UUID;

@Entity
@Table(name = "cliente")
@Audited
class ClienteJpa {
    @Id
    UUID id;

    @Column(nullable = false, length = 255)
    String nome;

    @Column(nullable = false, length = 14, unique = true)
    String documento;

    @Column(nullable = false, length = 254)
    String email;

    @Column(length = 20)
    String telefone;

    protected ClienteJpa() { }

    ClienteJpa(UUID id, String nome, String documento, String email, String telefone) {
        this.id = id;
        this.nome = nome;
        this.documento = documento;
        this.email = email;
        this.telefone = telefone;
    }
}
