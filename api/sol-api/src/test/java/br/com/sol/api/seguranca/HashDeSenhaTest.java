package br.com.sol.api.seguranca;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class HashDeSenhaTest {

    private final PasswordEncoder senhas = new SegurancaConfig().codificadorDeSenha();

    // Gerado pelo PasswordHasher do ASP.NET Core 10 (versão C# do servidor) para "Senha-da-Sol-ção-123":
    // formato V3, PBKDF2-HMAC-SHA512, 100 mil iterações.
    private static final String HASH_CSHARP =
            "AQAAAAIAAYagAAAAELBOOTw30tBM2/Q75OcSVioygOdZa1ouLoy6hYWWy3mFDglIVbqQLa/KWSNOiLK85g==";

    @Test
    void hashNovoUsaPbkdf2ComPrefixoEConfere() {
        String hash = senhas.encode("uma senha comprida");
        assertThat(hash).startsWith("{" + SegurancaConfig.ID_HASH + "}");
        assertThat(senhas.matches("uma senha comprida", hash)).isTrue();
        assertThat(senhas.matches("outra senha", hash)).isFalse();
        assertThat(senhas.upgradeEncoding(hash)).isFalse();
        assertThat(senhas.encode("uma senha comprida")).isNotEqualTo(hash);   // sal diferente a cada vez
    }

    @Test
    void senhaDaVersaoCSharpContinuaValendoEPedeHashNovo() {
        assertThat(senhas.matches("Senha-da-Sol-ção-123", HASH_CSHARP)).isTrue();
        assertThat(senhas.matches("Senha-da-Sol-cao-123", HASH_CSHARP)).isFalse();
        assertThat(senhas.upgradeEncoding(HASH_CSHARP)).isTrue();
    }

    @Test
    void hashEstranhoNuncaConfereNemLancaExcecao() {
        assertThat(senhas.matches("x", "nada a ver")).isFalse();
        assertThat(senhas.matches("x", "")).isFalse();
        assertThat(senhas.matches("x", "{bcrypt}$2a$10$abc")).isFalse();
        assertThat(senhas.matches("x", "AQAAAAI=")).isFalse();
        // V3 com 2 bilhões de iterações: recusado sem calcular
        assertThat(senhas.matches("x", "AQAAAAJ/////AAAAEAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA")).isFalse();
    }
}
