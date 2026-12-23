package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.cliente.DocumentoJaCadastradoException;
import br.com.fiap.oficina.application.cliente.CadastroVinculadoException;
import br.com.fiap.oficina.application.seguranca.NomeUsuarioJaCadastradoException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = ClientesController.class)
class TratamentoErrosClientes {
    @ExceptionHandler(CadastroVinculadoException.class)
    ResponseEntity<ErroApi> vinculado(CadastroVinculadoException erro) {
        return resposta(HttpStatus.CONFLICT, erro.getMessage(), "CADASTRO_VINCULADO");
    }
    @ExceptionHandler(DocumentoJaCadastradoException.class)
    ResponseEntity<ErroApi> duplicado(DocumentoJaCadastradoException erro) {
        return resposta(HttpStatus.CONFLICT, erro.getMessage(), "DOCUMENTO_DUPLICADO");
    }

    @ExceptionHandler(NomeUsuarioJaCadastradoException.class)
    ResponseEntity<ErroApi> nomeUsuarioDuplicado(NomeUsuarioJaCadastradoException erro) {
        return resposta(HttpStatus.CONFLICT, erro.getMessage(), "NOME_USUARIO_DUPLICADO");
    }

    @ExceptionHandler(ClienteNaoEncontradoException.class)
    ResponseEntity<ErroApi> naoEncontrado(ClienteNaoEncontradoException erro) {
        return resposta(HttpStatus.NOT_FOUND, erro.getMessage(), "CLIENTE_NAO_ENCONTRADO");
    }

    @ExceptionHandler(br.com.fiap.oficina.application.cliente.ClienteNaoEncontradoException.class)
    ResponseEntity<ErroApi> clienteNaoEncontrado(br.com.fiap.oficina.application.cliente.ClienteNaoEncontradoException erro) {
        return resposta(HttpStatus.NOT_FOUND, erro.getMessage(), "CLIENTE_NAO_ENCONTRADO");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ErroApi> invalido(IllegalArgumentException erro) {
        return resposta(HttpStatus.BAD_REQUEST, erro.getMessage(), "DADOS_INVALIDOS");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    ResponseEntity<ErroApi> requisicaoInvalida(Exception erro) {
        return resposta(HttpStatus.BAD_REQUEST, "Requisição inválida ou incompleta", "REQUISICAO_INVALIDA");
    }

    private ResponseEntity<ErroApi> resposta(HttpStatus status, String detail, String code) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
                .body(new ErroApi(status.value(), detail, code));
    }
}
