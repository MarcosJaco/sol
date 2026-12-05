package br.com.sol.api.erro;

import br.com.sol.api.seguranca.CorpoGrandeDemais;
import br.com.sol.api.seguranca.Caminhos;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Transforma exceções em respostas JSON padronizadas. Erro inesperado vira 500 genérico:
 * o detalhe vai só para o log do servidor, nunca para quem fez o pedido.
 */
@RestControllerAdvice
public class ManipuladorDeErros {

    private static final Logger log = LoggerFactory.getLogger(ManipuladorDeErros.class);
    private static final MediaType PROBLEMA = MediaType.parseMediaType(Problema.TIPO);

    @ExceptionHandler(ErroApi.class)
    ResponseEntity<Problema> erroApi(ErroApi e) {
        return responder(e.problema());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Problema> jsonInvalido(HttpMessageNotReadableException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof CorpoGrandeDemais) return responder(new Problema("Pedido grande demais.", 413));
        }
        return responder(new Problema("JSON inválido. Confira o formato dos dados enviados.", 400));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<Problema> tipoNaoSuportado() {
        return responder(new Problema("Envie os dados em JSON (Content-Type: application/json).", 415));
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    ResponseEntity<Problema> tipoNaoAceito() {
        return responder(new Problema("Esta rota responde só em JSON.", 406));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<Problema> metodoNaoPermitido() {
        return responder(new Problema("Método não permitido nesta rota.", 405));
    }

    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<Problema> parametroInvalido() {
        return responder(new Problema("Parâmetro inválido.", 400));
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    ResponseEntity<Problema> naoEncontrado(HttpServletRequest pedido) {
        String titulo = Caminhos.ehApi(Caminhos.de(pedido)) ? "Rota da API não encontrada." : "Página não encontrada.";
        return responder(new Problema(titulo, 404));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Problema> inesperado(Exception e, HttpServletRequest pedido) {
        log.error("Erro ao atender {} {}", pedido.getMethod(), Caminhos.paraLog(Caminhos.de(pedido)), e);
        return responder(new Problema("Erro interno. Tente de novo em instantes.", 500));
    }

    private static ResponseEntity<Problema> responder(Problema p) {
        return ResponseEntity.status(p.status()).contentType(PROBLEMA).body(p);
    }
}
