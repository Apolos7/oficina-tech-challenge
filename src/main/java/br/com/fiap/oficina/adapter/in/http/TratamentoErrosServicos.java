package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.servico.ServicoNaoEncontradoException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = ServicosController.class)
class TratamentoErrosServicos {
    @ExceptionHandler(ServicoNaoEncontradoException.class)
    ResponseEntity<ErroApi> naoEncontrado(ServicoNaoEncontradoException erro) {
        return resposta(HttpStatus.NOT_FOUND, erro.getMessage(), "SERVICO_NAO_ENCONTRADO");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ErroApi> invalido(IllegalArgumentException erro) {
        return resposta(HttpStatus.BAD_REQUEST, erro.getMessage(), "DADOS_INVALIDOS");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class, MethodArgumentNotValidException.class})
    ResponseEntity<ErroApi> requisicaoInvalida(Exception erro) {
        return resposta(HttpStatus.BAD_REQUEST, "Requisição inválida ou incompleta", "REQUISICAO_INVALIDA");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErroApi> vinculado(DataIntegrityViolationException erro) {
        return resposta(HttpStatus.CONFLICT, "Serviço possui vínculos que impedem a operação", "SERVICO_VINCULADO");
    }

    private ResponseEntity<ErroApi> resposta(HttpStatus status, String detalhe, String codigo) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(new ErroApi(status.value(), detalhe, codigo));
    }
}
