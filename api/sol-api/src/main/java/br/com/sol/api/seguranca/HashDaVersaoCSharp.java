package br.com.sol.api.seguranca;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Confere senhas gravadas pela versão anterior do servidor (C#, PasswordHasher do ASP.NET Core,
 * formato "V3"). Só confere, nunca gera: no primeiro login certo o AdminService refaz o hash
 * no formato atual (PBKDF2-SHA256 com 600 mil iterações).
 *
 * Formato V3, em Base64: 0x01 | algoritmo (4 bytes) | iterações (4) | tamanho do sal (4) | sal | chave.
 * Algoritmo: 0 = HMAC-SHA1, 1 = HMAC-SHA256, 2 = HMAC-SHA512. Inteiros em big-endian.
 */
final class HashDaVersaoCSharp implements PasswordEncoder {

    private static final String[] ALGORITMOS = {"PBKDF2WithHmacSHA1", "PBKDF2WithHmacSHA256", "PBKDF2WithHmacSHA512"};
    private static final int MAX_ITERACOES = 1_000_000;   // hash adulterado não trava o servidor

    @Override
    public String encode(CharSequence senha) {
        throw new UnsupportedOperationException("Formato antigo: só serve para conferir.");
    }

    @Override
    public boolean matches(CharSequence senha, String hash) {
        if (senha == null || hash == null) return false;
        byte[] b;
        try {
            b = Base64.getDecoder().decode(hash);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (b.length < 13 + 16 + 16 || b[0] != 0x01) return false;
        ByteBuffer buf = ByteBuffer.wrap(b, 1, 12);   // ByteBuffer já lê em big-endian
        int algoritmo = buf.getInt();
        int iteracoes = buf.getInt();
        int tamanhoSal = buf.getInt();
        if (algoritmo < 0 || algoritmo >= ALGORITMOS.length || iteracoes < 1 || iteracoes > MAX_ITERACOES
                || tamanhoSal < 16 || tamanhoSal > b.length - 13 - 16) {
            return false;
        }
        byte[] sal = Arrays.copyOfRange(b, 13, 13 + tamanhoSal);
        byte[] esperado = Arrays.copyOfRange(b, 13 + tamanhoSal, b.length);

        // O Java converte a senha para UTF-8 antes do PBKDF2, igual ao .NET.
        PBEKeySpec spec = new PBEKeySpec(senha.toString().toCharArray(), sal, iteracoes, esperado.length * 8);
        try {
            byte[] calculado = SecretKeyFactory.getInstance(ALGORITMOS[algoritmo]).generateSecret(spec).getEncoded();
            return MessageDigest.isEqual(calculado, esperado);   // comparação em tempo constante
        } catch (GeneralSecurityException e) {
            return false;
        } finally {
            spec.clearPassword();
        }
    }
}
