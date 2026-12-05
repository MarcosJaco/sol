package br.com.sol.api.seguranca;

import jakarta.servlet.http.HttpServletRequest;

/** Utilidades sobre o caminho pedido. */
public final class Caminhos {

    private Caminhos() {}

    /**
     * Caminho já decodificado e normalizado pelo Tomcat (o mesmo que o Spring usa para escolher a rota).
     * Usar a URI crua deixaria passar truques como /%61pi/excursoes.
     */
    public static String de(HttpServletRequest pedido) {
        String caminho = pedido.getServletPath();
        if (pedido.getPathInfo() != null) caminho += pedido.getPathInfo();
        return caminho.isEmpty() ? "/" : caminho;
    }

    public static boolean ehApi(String caminho) {
        return caminho.equals("/api") || caminho.startsWith("/api/");
    }

    /** Tira quebras de linha e caracteres de controle antes de gravar no log (evita linhas forjadas). */
    public static String paraLog(String texto) {
        if (texto == null) return "";
        StringBuilder sb = new StringBuilder(Math.min(texto.length(), 200));
        texto.codePoints().limit(200).forEach(c -> sb.append(Character.isISOControl(c) ? "·" : Character.toString(c)));
        return sb.toString();
    }
}
