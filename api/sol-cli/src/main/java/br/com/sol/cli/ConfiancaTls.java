package br.com.sol.cli;

import java.net.Socket;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509ExtendedTrustManager;

/**
 * Decide se o certificado do servidor é confiável. Aceita o que o Java confia (autoridades como o
 * Let's Encrypt) e, no Windows, também o que o Windows confia (onde o configurar.ps1 instala o
 * certificado local). A verificação completa (cadeia, validade e nome do servidor) continua sendo
 * a padrão do Java: aqui não existe "ignorar erro de certificado".
 */
final class ConfiancaTls extends X509ExtendedTrustManager {

    private final List<X509ExtendedTrustManager> gerentes;
    private volatile X509Certificate recebido;

    private ConfiancaTls(List<X509ExtendedTrustManager> gerentes) {
        this.gerentes = gerentes;
    }

    static ConfiancaTls criar() throws Exception {
        List<X509ExtendedTrustManager> gerentes = new ArrayList<>();
        gerentes.add(gerente(null));   // autoridades padrão do Java (cacerts)
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) {
            try {
                KeyStore windows = KeyStore.getInstance("Windows-ROOT");
                windows.load(null, null);
                gerentes.add(gerente(windows));
            } catch (Exception e) {
                // sem acesso ao repositório do Windows: fica só com o do Java
            }
        }
        return new ConfiancaTls(gerentes);
    }

    private static X509ExtendedTrustManager gerente(KeyStore repositorio) throws Exception {
        TrustManagerFactory fabrica = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        fabrica.init(repositorio);
        for (TrustManager tm : fabrica.getTrustManagers()) {
            if (tm instanceof X509ExtendedTrustManager x) return x;
        }
        throw new IllegalStateException("Nenhum verificador de certificado X.509 disponível.");
    }

    /** Último certificado apresentado pelo servidor (para mostrar na tela, aceito ou não). */
    X509Certificate recebido() {
        return recebido;
    }

    private interface Verificacao {
        void com(X509ExtendedTrustManager g) throws CertificateException;
    }

    private void verificar(X509Certificate[] cadeia, Verificacao v) throws CertificateException {
        if (cadeia != null && cadeia.length > 0) recebido = cadeia[0];
        CertificateException ultimo = new CertificateException("Certificado não confiável.");
        for (X509ExtendedTrustManager g : gerentes) {
            try {
                v.com(g);
                return;
            } catch (CertificateException e) {
                ultimo = e;
            }
        }
        throw ultimo;
    }

    @Override
    public void checkServerTrusted(X509Certificate[] cadeia, String tipo, SSLEngine conexao) throws CertificateException {
        verificar(cadeia, g -> g.checkServerTrusted(cadeia, tipo, conexao));
    }

    @Override
    public void checkServerTrusted(X509Certificate[] cadeia, String tipo, Socket conexao) throws CertificateException {
        verificar(cadeia, g -> g.checkServerTrusted(cadeia, tipo, conexao));
    }

    @Override
    public void checkServerTrusted(X509Certificate[] cadeia, String tipo) throws CertificateException {
        verificar(cadeia, g -> g.checkServerTrusted(cadeia, tipo));
    }

    @Override
    public void checkClientTrusted(X509Certificate[] cadeia, String tipo, SSLEngine conexao) throws CertificateException {
        throw new CertificateException("Este programa não aceita conexões de entrada.");
    }

    @Override
    public void checkClientTrusted(X509Certificate[] cadeia, String tipo, Socket conexao) throws CertificateException {
        throw new CertificateException("Este programa não aceita conexões de entrada.");
    }

    @Override
    public void checkClientTrusted(X509Certificate[] cadeia, String tipo) throws CertificateException {
        throw new CertificateException("Este programa não aceita conexões de entrada.");
    }

    @Override
    public X509Certificate[] getAcceptedIssuers() {
        return gerentes.stream().flatMap(g -> Arrays.stream(g.getAcceptedIssuers())).toArray(X509Certificate[]::new);
    }
}
