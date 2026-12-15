package br.com.fiap.oficina.adapter.out.persistence;

import org.hibernate.envers.RevisionListener;

class RevisaoAuditoriaListener implements RevisionListener {
    @Override
    public void newRevision(Object revisionEntity) {
        ((RevisaoAuditoria) revisionEntity).actorId = IdentidadeAuditoria.usuarioAtual();
    }
}
