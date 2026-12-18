package br.com.fiap.oficina.adapter.in.http;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = ConsultaOrdensController.class)
class TratamentoErrosConsultaOrdens {
    @ExceptionHandler(OrdemNaoEncontradaException.class)
    ResponseEntity<ErroApi> ausente(OrdemNaoEncontradaException erro) { return resposta(HttpStatus.NOT_FOUND, erro.getMessage(), "ORDEM_NAO_ENCONTRADA"); }
    @ExceptionHandler({MethodArgumentTypeMismatchException.class, IllegalArgumentException.class})
    ResponseEntity<ErroApi> invalido(Exception erro) { return resposta(HttpStatus.BAD_REQUEST, "Filtro ou identificador inválido", "REQUISICAO_INVALIDA"); }
    private ResponseEntity<ErroApi> resposta(HttpStatus status, String detalhe, String codigo) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(new ErroApi(status.value(), detalhe, codigo));
    }
}
