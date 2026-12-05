package br.com.sol.api.seguranca;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * Impressão digital curta do hash da senha, gravada dentro do token.
 * Quando a senha muda, a impressão muda e todo token emitido antes deixa de valer
 * (trocar a senha encerra as outras sessões abertas).
 */
public final class VersaoDaSenha {

    private VersaoDaSenha() {}

    public static String de(String senhaHash) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(senhaHash.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(h).substring(0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);   // SHA-256 existe em toda JVM
        }
    }
}
