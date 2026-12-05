package br.com.sol.api.seguranca;

import br.com.sol.api.erro.RespostaJson;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limite de requisições na API, por IP: 120 por minuto no geral e 5 por minuto
 * no login e na troca de senha (contra tentativa de senha por força bruta).
 */
@Component
@Order(-280)
public class FiltroLimiteDeRequisicoes extends OncePerRequestFilter {

    static final int LIMITE_GERAL = 120;
    static final int LIMITE_LOGIN = 5;

    private static final Logger log = LoggerFactory.getLogger(FiltroLimiteDeRequisicoes.class);

    private final JanelasFixas janelas;

    public FiltroLimiteDeRequisicoes(JanelasFixas janelas) {
        this.janelas = janelas;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest pedido) {
        return !Caminhos.ehApi(Caminhos.de(pedido));   // arquivos do site não contam
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String ip = pedido.getRemoteAddr();   // IP real do visitante, mesmo atrás do Nginx
        JanelasFixas.Resultado geral = janelas.registrar("geral:" + ip, LIMITE_GERAL);
        if (!geral.permitido()) {
            recusar(resposta, geral);
            return;
        }
        if (ehLoginOuSenha(pedido)) {
            JanelasFixas.Resultado login = janelas.registrar("login:" + ip, LIMITE_LOGIN);
            if (!login.permitido()) {
                log.warn("Limite de tentativas de login atingido para {}", ip);
                recusar(resposta, login);
                return;
            }
        }
        cadeia.doFilter(pedido, resposta);
    }

    private static boolean ehLoginOuSenha(HttpServletRequest pedido) {
        String caminho = Caminhos.de(pedido);
        return "POST".equals(pedido.getMethod())
                && (caminho.equals("/api/admin/login") || caminho.equals("/api/admin/senha"));
    }

    private static void recusar(HttpServletResponse resposta, JanelasFixas.Resultado r) throws IOException {
        resposta.setHeader("Retry-After", Long.toString(r.segundosParaLiberar()));
        RespostaJson.problema(resposta, 429, "Muitas requisições. Aguarde um minuto.");
    }
}
