package br.com.fiap.oficina.adapter.in.http;

import br.com.fiap.oficina.application.veiculo.ClienteNaoEncontradoException;
import br.com.fiap.oficina.application.veiculo.PlacaJaCadastradaException;
import br.com.fiap.oficina.application.veiculo.VeiculoNaoEncontradoException;
import br.com.fiap.oficina.application.cliente.CadastroVinculadoException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = VeiculosController.class)
class TratamentoErrosVeiculos {
    @ExceptionHandler(CadastroVinculadoException.class)
    ResponseEntity<ErroApi> vinculado(CadastroVinculadoException erro) { return resposta(HttpStatus.CONFLICT, erro.getMessage(), "CADASTRO_VINCULADO"); }
    @ExceptionHandler(ClienteNaoEncontradoException.class)
    ResponseEntity<ErroApi> clienteAusente(ClienteNaoEncontradoException erro) { return resposta(HttpStatus.NOT_FOUND, erro.getMessage(), "CLIENTE_NAO_ENCONTRADO"); }
    @ExceptionHandler(VeiculoNaoEncontradoException.class)
    ResponseEntity<ErroApi> veiculoAusente(VeiculoNaoEncontradoException erro) { return resposta(HttpStatus.NOT_FOUND, erro.getMessage(), "VEICULO_NAO_ENCONTRADO"); }
    @ExceptionHandler(PlacaJaCadastradaException.class)
    ResponseEntity<ErroApi> placaDuplicada(PlacaJaCadastradaException erro) { return resposta(HttpStatus.CONFLICT, erro.getMessage(), "PLACA_DUPLICADA"); }
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ErroApi> invalido(IllegalArgumentException erro) { return resposta(HttpStatus.BAD_REQUEST, erro.getMessage(), "DADOS_INVALIDOS"); }
    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ErroApi> requisicaoInvalida(Exception erro) { return resposta(HttpStatus.BAD_REQUEST, "Requisição inválida ou incompleta", "REQUISICAO_INVALIDA"); }
    private ResponseEntity<ErroApi> resposta(HttpStatus status, String detalhe, String codigo) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(new ErroApi(status.value(), detalhe, codigo));
    }
}
