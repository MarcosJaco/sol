package br.com.sol.cli;

import br.com.sol.cli.Modelos.Problema;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSession;

/**
 * Fala com o servidor, sempre por HTTPS. Valida o certificado (nunca aceita certificado inválido)
 * e mostra, a cada requisição, o método, a rota, o código de resposta, o tempo e a versão do TLS.
 */
final class Api {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneId.systemDefault());
    private static final Map<Integer, String> FRASES = Map.ofEntries(
            Map.entry(200, "OK"), Map.entry(204, "No Content"), Map.entry(400, "Bad Request"),
            Map.entry(401, "Unauthorized"), Map.entry(403, "Forbidden"), Map.entry(404, "Not Found"),
            Map.entry(405, "Method Not Allowed"), Map.entry(409, "Conflict"), Map.entry(413, "Content Too Large"),
            Map.entry(415, "Unsupported Media Type"), Map.entry(422, "Unprocessable Content"),
            Map.entry(429, "Too Many Requests"), Map.entry(500, "Internal Server Error"));

    private final URI base;
    private final Tela tela;
    private final ConfiancaTls confianca;
    private final HttpClient http;
    private final ObjectMapper json = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS, true);
    private boolean certificadoMostrado;
    private String token;

    Api(URI base, Tela tela) throws Exception {
        this.base = base;
        this.tela = tela;
        this.confianca = ConfiancaTls.criar();
        SSLContext tls = SSLContext.getInstance("TLS");
        tls.init(null, new javax.net.ssl.TrustManager[] {confianca}, null);
        this.http = HttpClient.newBuilder()
                .sslContext(tls)
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    void token(String token) {
        this.token = token;
    }

    boolean temToken() {
        return token != null;
    }

    <T> T get(String rota, TypeReference<T> tipo) throws FalhaApi {
        return enviar("GET", rota, null, tipo);
    }

    <T> T post(String rota, Object corpo, TypeReference<T> tipo) throws FalhaApi {
        return enviar("POST", rota, corpo, tipo);
    }

    <T> T patch(String rota, Object corpo, TypeReference<T> tipo) throws FalhaApi {
        return enviar("PATCH", rota, corpo, tipo);
    }

    private <T> T enviar(String metodo, String rota, Object corpo, TypeReference<T> tipo) throws FalhaApi {
        HttpRequest.Builder req = HttpRequest.newBuilder(base.resolve(rota))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json")
                .header("User-Agent", "SolCli/2.0 (Java " + Runtime.version().feature() + ")");
        if (token != null) req.header("Authorization", "Bearer " + token);
        try {
            req.method(metodo, corpo == null ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(corpo)));
            if (corpo != null) req.header("Content-Type", "application/json");
        } catch (IOException e) {
            throw new FalhaApi("Não foi possível montar o pedido: " + e.getMessage());
        }

        long inicio = System.nanoTime();
        HttpResponse<byte[]> resp;
        try {
            resp = http.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FalhaApi("Consulta interrompida.");
        } catch (IOException e) {
            throw traduzir(e);
        }
        long ms = (System.nanoTime() - inicio) / 1_000_000;

        int status = resp.statusCode();
        String codigo = status + " " + FRASES.getOrDefault(status, "");
        String rotaMostrada = resp.uri().getRawPath() + (resp.uri().getRawQuery() == null ? "" : "?" + resp.uri().getRawQuery());
        tela.linha(tela.apagado(tela.seta() + " " + metodo + " " + rotaMostrada + "  " + tela.volta() + " ")
                + (status < 400 ? tela.verde(codigo.strip()) : tela.vermelho(codigo.strip()))
                + tela.apagado(" " + tela.ponto() + " " + ms + " ms " + tela.ponto() + " " + protocolo(resp)));
        if (!certificadoMostrado) {
            resp.sslSession().ifPresent(s -> tela.cinza("  certificado verificado: " + descrever(s)));
            certificadoMostrado = true;
        }

        if (status >= 400) {
            Problema p = null;
            try {
                p = json.readValue(resp.body(), Problema.class);
            } catch (IOException e) {
                // resposta de erro sem JSON
            }
            String titulo = p != null && p.title() != null ? p.title() : "Erro " + status;
            String detalhes = p == null || p.errors() == null ? null
                    : p.errors().values().stream().flatMap(List::stream).collect(Collectors.joining("\n"));
            throw new FalhaApi(titulo, detalhes, status);
        }
        try {
            return status == 204 || tipo == null ? null : json.readValue(resp.body(), tipo);
        } catch (IOException e) {
            throw new FalhaApi("Resposta do servidor em formato inesperado.", e.getMessage(), status);
        }
    }

    private FalhaApi traduzir(IOException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SSLHandshakeException) {
                X509Certificate c = confianca.recebido();
                String recebido = c == null ? "nenhum" : descrever(c);
                return new FalhaApi("Conexão recusada: o certificado do servidor não é confiável.",
                        "Certificado recebido: " + recebido + "\n"
                                + "Motivo: " + t.getMessage() + "\n"
                                + "No computador, rode uma vez: powershell -ExecutionPolicy Bypass -File api\\configurar.ps1");
            }
        }
        if (e instanceof HttpConnectTimeoutException || e instanceof ConnectException) {
            return new FalhaApi("Não foi possível falar com o servidor em " + base + ".",
                    "Confira se o servidor está rodando (java -jar api/sol-api/target/sol-api.jar) e se o endereço está certo.");
        }
        if (e instanceof HttpTimeoutException) {
            return new FalhaApi("O servidor demorou demais para responder.");
        }
        return new FalhaApi("Falha na comunicação com o servidor.", e.getMessage());
    }

    private String protocolo(HttpResponse<?> resp) {
        String http = resp.version() == HttpClient.Version.HTTP_2 ? "HTTP/2" : "HTTP/1.1";
        return resp.sslSession()
                .map(s -> http + " " + tela.ponto() + " " + s.getProtocol().replace("TLSv", "TLS ") + " " + tela.ponto() + " " + s.getCipherSuite())
                .orElse(http + " · sem TLS");
    }

    private static String descrever(SSLSession s) {
        try {
            Certificate[] cadeia = s.getPeerCertificates();
            return cadeia.length > 0 && cadeia[0] instanceof X509Certificate c ? descrever(c) : "?";
        } catch (Exception e) {
            return "?";
        }
    }

    /** "CN=localhost, emitido por Let's Encrypt, válido até 03/03/2027". */
    static String descrever(X509Certificate c) {
        String sujeito = campo(c.getSubjectX500Principal().getName(), "CN");
        String emissor = campo(c.getIssuerX500Principal().getName(), "O");
        if (emissor == null) emissor = campo(c.getIssuerX500Principal().getName(), "CN");
        boolean proprio = c.getSubjectX500Principal().equals(c.getIssuerX500Principal());
        return (sujeito == null ? c.getSubjectX500Principal().getName() : sujeito)
                + (proprio ? " (certificado local, autoassinado)" : ", emitido por " + emissor)
                + ", válido até " + DATA.format(c.getNotAfter().toInstant());
    }

    private static String campo(String nomeX500, String tipo) {
        try {
            for (Rdn r : new LdapName(nomeX500).getRdns()) {
                if (r.getType().equalsIgnoreCase(tipo)) return r.getValue().toString();
            }
        } catch (Exception e) {
            // nome fora do padrão
        }
        return null;
    }
}
