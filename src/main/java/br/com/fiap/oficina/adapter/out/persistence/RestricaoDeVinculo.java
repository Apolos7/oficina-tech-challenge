package br.com.fiap.oficina.adapter.out.persistence;

import br.com.fiap.oficina.application.cliente.CadastroVinculadoException;
import org.springframework.dao.DataIntegrityViolationException;
import java.sql.SQLException;

final class RestricaoDeVinculo {
    private RestricaoDeVinculo() { }

    static RuntimeException traduzir(DataIntegrityViolationException erro) {
        if (erro.getMostSpecificCause() instanceof SQLException sql
                && ("23503".equals(sql.getSQLState()) || "23506".equals(sql.getSQLState()))) {
            return new CadastroVinculadoException();
        }
        return erro;
    }
}
