package br.com.sol.api.erro;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Erros que acontecem fora dos controllers (num filtro, por exemplo) também saem
 * no mesmo formato JSON, sem página de erro com versão do servidor ou stack trace.
 */
@RestController
public class ControladorDeErro implements ErrorController {

    @RequestMapping("/error")
    ResponseEntity<Problema> erro(HttpServletRequest pedido) {
        Object codigo = pedido.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int status = codigo instanceof Integer i ? i : 500;
        HttpStatus http = HttpStatus.resolve(status);
        String titulo = switch (status) {
            case 400 -> "Pedido inválido.";
            case 401 -> "Faça login na área da Solange.";
            case 403 -> "Acesso negado.";
            case 404 -> "Página não encontrada.";
            case 413 -> "Pedido grande demais.";
            default -> status >= 500 ? "Erro interno. Tente de novo em instantes."
                    : http != null ? http.getReasonPhrase() : "Erro.";
        };
        return ResponseEntity.status(status).contentType(MediaType.parseMediaType(Problema.TIPO))
                .body(new Problema(titulo, status));
    }
}
