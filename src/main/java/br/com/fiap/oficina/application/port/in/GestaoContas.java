package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.seguranca.DadosConta;
import java.util.List;

public interface GestaoContas {
    DadosConta criar(String nomeUsuario, String senhaInicial, List<String> papeis);
    List<DadosConta> listar();
}
