package br.com.fiap.oficina.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

@Entity
@Table(name = "REVINFO")
@RevisionEntity(RevisaoAuditoriaListener.class)
class RevisaoAuditoria {
    @Id
    @RevisionNumber
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "REV")
    Integer id;

    @RevisionTimestamp
    @Column(name = "REVTSTMP", nullable = false)
    long instante;

    @Column(name = "ACTOR_ID", length = 255)
    String actorId;

    protected RevisaoAuditoria() { }
}
