package br.com.fiap.oficina.application.port.in;

import br.com.fiap.oficina.application.seguranca.DadosContaProfissional;
import java.util.List;

public interface GestaoContasProfissionais {
    DadosContaProfissional criar(String nomeUsuario, String senhaInicial, List<String> papeis);
    List<DadosContaProfissional> listar();
}
