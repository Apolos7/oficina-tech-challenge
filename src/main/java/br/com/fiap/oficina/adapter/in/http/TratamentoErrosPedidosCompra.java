package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.ordemservico.RecursoCompraNaoEncontradoException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = PedidosCompraController.class)
class TratamentoErrosPedidosCompra {
    @ExceptionHandler(RecursoCompraNaoEncontradoException.class)
    ResponseEntity<ErroApi> ausente(RecursoCompraNaoEncontradoException erro) { return resposta(HttpStatus.NOT_FOUND, erro.getMessage(), "RECURSO_NAO_ENCONTRADO"); }
    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<ErroApi> conflito(IllegalStateException erro) { return resposta(HttpStatus.CONFLICT, erro.getMessage(), "OPERACAO_INVALIDA"); }
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ErroApi> invalido(IllegalArgumentException erro) { return resposta(HttpStatus.BAD_REQUEST, erro.getMessage(), "DADOS_INVALIDOS"); }
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ErroApi> requisicaoInvalida(Exception erro) { return resposta(HttpStatus.BAD_REQUEST, "Requisição inválida ou incompleta", "REQUISICAO_INVALIDA"); }
    private ResponseEntity<ErroApi> resposta(HttpStatus status, String detalhe, String codigo) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(new ErroApi(status.value(), detalhe, codigo));
    }
}
