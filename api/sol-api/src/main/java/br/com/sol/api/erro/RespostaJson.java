package br.com.sol.api.erro;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Escreve um erro em JSON direto na resposta (usado pelos filtros, que rodam antes dos controllers). */
public final class RespostaJson {

    private static final ObjectMapper JSON = new ObjectMapper();

    private RespostaJson() {}

    public static void problema(HttpServletResponse resposta, int status, String titulo) throws IOException {
        resposta.setStatus(status);
        resposta.setContentType(Problema.TIPO);
        resposta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resposta.setHeader("Cache-Control", "no-store");
        JSON.writeValue(resposta.getOutputStream(), new Problema(titulo, status));
    }
}
