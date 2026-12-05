package br.com.sol.api.seguranca;

import br.com.sol.api.admin.Usuario;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Emite o token JWT da área da Solange, assinado com HMAC-SHA256 e válido por 2 horas. */
@Service
public class TokenService {

    public static final String EMISSOR = "sol-volta-ao-mundo-api";
    public static final String PUBLICO = "sol-volta-ao-mundo-admin";
    public static final Duration VALIDADE = Duration.ofHours(2);

    public record Token(String valor, Instant expiraEm) {}

    private final JwtEncoder codificador;

    public TokenService(JwtEncoder codificador) {
        this.codificador = codificador;
    }

    public Token gerar(Usuario u) {
        Instant agora = Instant.now();
        Instant expira = agora.plus(VALIDADE);
        JwtClaimsSet dados = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer(EMISSOR)
                .audience(List.of(PUBLICO))
                .subject(u.getLogin())
                .issuedAt(agora)
                .expiresAt(expira)
                .claim("role", "admin")
                .claim("sv", VersaoDaSenha.de(u.getSenhaHash()))
                .build();
        JwsHeader cabecalho = JwsHeader.with(MacAlgorithm.HS256).build();
        String valor = codificador.encode(JwtEncoderParameters.from(cabecalho, dados)).getTokenValue();
        return new Token(valor, expira);
    }
}
