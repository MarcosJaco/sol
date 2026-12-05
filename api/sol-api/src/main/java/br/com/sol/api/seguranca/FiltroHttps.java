package br.com.sol.api.seguranca;

import br.com.sol.api.config.PropriedadesSol;
import br.com.sol.api.erro.RespostaJson;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * A API não responde por HTTP sem criptografia: devolve 400 sem nenhum dado.
 * (Redirecionar uma API para HTTPS não protege nada, porque o pedido já viajou aberto.)
 * As páginas do site são redirecionadas para HTTPS.
 *
 * Roda antes de tudo, inclusive da autenticação. Atrás do Nginx, a requisição conta como HTTPS
 * quando o Nginx avisa (X-Forwarded-Proto: https); ver server.forward-headers-strategy.
 */
@Component
@Order(-300)
public class FiltroHttps extends OncePerRequestFilter {

    private final int portaHttps;

    public FiltroHttps(PropriedadesSol props) {
        this.portaHttps = props.httpsPorta();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        boolean api = Caminhos.ehApi(Caminhos.de(pedido));
        if (!pedido.isSecure()) {
            if (api) {
                RespostaJson.problema(resposta, 400, "Use HTTPS. A API não aceita conexões sem criptografia.");
            } else {
                resposta.setStatus(307);
                resposta.setHeader("Location", enderecoHttps(pedido));
            }
            return;
        }
        if (api) resposta.setHeader("Cache-Control", "no-store");   // dado da API nunca fica em cache
        cadeia.doFilter(pedido, resposta);
    }

    private String enderecoHttps(HttpServletRequest pedido) {
        String porta = portaHttps == 443 || portaHttps <= 0 ? "" : ":" + portaHttps;
        String consulta = pedido.getQueryString() == null ? "" : "?" + pedido.getQueryString();
        return "https://" + pedido.getServerName() + porta + pedido.getRequestURI() + consulta;
    }
}
