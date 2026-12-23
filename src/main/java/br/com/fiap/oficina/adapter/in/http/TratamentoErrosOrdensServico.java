package br.com.fiap.oficina.adapter.in.http;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = {OrdensServicoController.class, PriorizacaoController.class})
class TratamentoErrosOrdensServico {
    @ExceptionHandler(OrdemNaoEncontradaException.class)
    ResponseEntity<ErroApi> ausente(OrdemNaoEncontradaException erro) { return resposta(HttpStatus.NOT_FOUND, erro.getMessage(), "ORDEM_NAO_ENCONTRADA"); }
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
