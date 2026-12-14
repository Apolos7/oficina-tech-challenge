package br.com.fiap.oficina.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.envers.Audited;

import java.util.UUID;

@Entity
@Table(name = "veiculo")
@Audited
class VeiculoJpa {
    @Id
    UUID id;

    @Column(name = "cliente_id", nullable = false)
    UUID clienteId;

    @Column(nullable = false, length = 7, unique = true)
    String placa;

    @Column(nullable = false)
    String marca;

    @Column(nullable = false)
    String modelo;

    @Column(nullable = false)
    int ano;

    protected VeiculoJpa() { }

    VeiculoJpa(UUID id, UUID clienteId, String placa, String marca, String modelo, int ano) {
        this.id = id;
        this.clienteId = clienteId;
        this.placa = placa;
        this.marca = marca;
        this.modelo = modelo;
        this.ano = ano;
    }
}
