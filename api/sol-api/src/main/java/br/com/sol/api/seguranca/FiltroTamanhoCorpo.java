package br.com.sol.api.seguranca;

import br.com.sol.api.erro.RespostaJson;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Nenhum pedido desta aplicação passa de alguns KB: corpo limitado a 64 KB.
 * Com Content-Length declarado, recusa na hora; sem ele (envio em partes), conta os bytes durante a leitura.
 */
@Component
@Order(-290)
public class FiltroTamanhoCorpo extends OncePerRequestFilter {

    public static final int LIMITE = 64 * 1024;

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        long tamanho = pedido.getContentLengthLong();
        if (tamanho > LIMITE) {
            RespostaJson.problema(resposta, 413, "Pedido grande demais.");
            return;
        }
        cadeia.doFilter(tamanho < 0 ? new PedidoLimitado(pedido) : pedido, resposta);
    }

    private static final class PedidoLimitado extends HttpServletRequestWrapper {

        private ServletInputStream entrada;

        PedidoLimitado(HttpServletRequest pedido) {
            super(pedido);
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            if (entrada == null) entrada = new EntradaLimitada(super.getInputStream());
            return entrada;
        }

        @Override
        public BufferedReader getReader() throws IOException {
            String cs = getCharacterEncoding() == null ? StandardCharsets.UTF_8.name() : getCharacterEncoding();
            return new BufferedReader(new InputStreamReader(getInputStream(), cs));
        }
    }

    private static final class EntradaLimitada extends ServletInputStream {

        private final ServletInputStream original;
        private long lidos;

        EntradaLimitada(ServletInputStream original) {
            this.original = original;
        }

        @Override
        public int read() throws IOException {
            int b = original.read();
            if (b >= 0) contar(1);
            return b;
        }

        @Override
        public int read(byte[] buffer, int inicio, int tamanho) throws IOException {
            int n = original.read(buffer, inicio, tamanho);
            if (n > 0) contar(n);
            return n;
        }

        private void contar(int n) throws CorpoGrandeDemais {
            lidos += n;
            if (lidos > LIMITE) throw new CorpoGrandeDemais();
        }

        @Override
        public boolean isFinished() {
            return original.isFinished();
        }

        @Override
        public boolean isReady() {
            return original.isReady();
        }

        @Override
        public void setReadListener(ReadListener ouvinte) {
            original.setReadListener(ouvinte);
        }
    }
}
