package br.com.sol.api.seguranca;

import br.com.sol.api.config.ConfiguracaoFaltando;
import br.com.sol.api.config.PropriedadesSol;
import br.com.sol.api.erro.RespostaJson;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

/**
 * Quem pode acessar o quê, cabeçalhos de segurança do navegador, hash de senha e JWT.
 */
@Configuration
public class SegurancaConfig {

    /** O site só carrega scripts de si mesmo e das duas CDNs do globo; fontes do Google Fonts. */
    static final String CSP = "default-src 'self'; "
            + "script-src 'self' https://cdnjs.cloudflare.com https://cdn.jsdelivr.net; "
            + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; "
            + "font-src https://fonts.gstatic.com; "
            + "img-src 'self' data:; media-src 'self'; "
            + "connect-src 'self' https://cdn.jsdelivr.net; "
            + "object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    /** PBKDF2-HMAC-SHA256 com 600 mil iterações (recomendação da OWASP) e sal aleatório de 16 bytes. */
    static final String ID_HASH = "pbkdf2-sha256-600k";

    @Bean
    SecurityFilterChain regras(HttpSecurity http, PropriedadesSol props, ConversorDeToken conversor) throws Exception {
        AuthenticationEntryPoint semLogin = (pedido, resposta, e) -> {
            resposta.setHeader("WWW-Authenticate", "Bearer");
            RespostaJson.problema(resposta, 401, "Faça login na área da Solange.");
        };
        AccessDeniedHandler negado = (pedido, resposta, e) -> RespostaJson.problema(resposta, 403, "Acesso negado.");

        // O token só é lido nas rotas protegidas. Nas públicas (e no próprio login) ele é ignorado,
        // então um token vencido esquecido no cabeçalho não atrapalha a consulta.
        DefaultBearerTokenResolver leitorPadrao = new DefaultBearerTokenResolver();
        BearerTokenResolver leitorDoToken = pedido -> {
            String caminho = Caminhos.de(pedido);
            return caminho.startsWith("/api/admin/") && !caminho.equals("/api/admin/login") ? leitorPadrao.resolve(pedido) : null;
        };

        http
            // O token vai no cabeçalho Authorization, não em cookie: não há sessão nem CSRF a proteger.
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .requestCache(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.POST, "/api/admin/login").permitAll()
                .requestMatchers("/api/admin/**").hasRole("admin")
                .anyRequest().permitAll())
            .oauth2ResourceServer(o -> o
                .bearerTokenResolver(leitorDoToken)
                .jwt(j -> j.jwtAuthenticationConverter(conversor))
                .authenticationEntryPoint(semLogin)
                .accessDeniedHandler(negado))
            .exceptionHandling(e -> e.authenticationEntryPoint(semLogin).accessDeniedHandler(negado))
            .headers(h -> {
                h.contentSecurityPolicy(c -> c.policyDirectives(CSP));
                h.frameOptions(f -> f.deny());
                h.referrerPolicy(r -> r.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN));
                h.addHeaderWriter(new StaticHeadersWriter("Permissions-Policy", "camera=(), microphone=(), geolocation=()"));
                h.cacheControl(c -> c.disable());   // a API já manda no-store; arquivos do site podem ficar em cache
                if (props.hsts()) {
                    h.httpStrictTransportSecurity(s -> s.maxAgeInSeconds(Duration.ofDays(180).toSeconds()).includeSubDomains(false));
                } else {
                    h.httpStrictTransportSecurity(s -> s.disable());   // no computador, HSTS em localhost atrapalharia outros projetos
                }
            });
        return http.build();
    }

    @Bean
    PasswordEncoder codificadorDeSenha() {
        var pbkdf2 = new Pbkdf2PasswordEncoder("", 16, 600_000, Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);
        var codificador = new DelegatingPasswordEncoder(ID_HASH, Map.of(ID_HASH, pbkdf2));
        // Hash sem o prefixo {id}: pode ser da versão anterior (C#). Confere nesse formato e, se der certo,
        // o login refaz o hash no formato atual. Qualquer outro formato nunca confere (sem lançar exceção).
        codificador.setDefaultPasswordEncoderForMatches(new HashDaVersaoCSharp());
        return codificador;
    }

    /** Chave do JWT, lida dos segredos. Exige pelo menos 32 bytes (256 bits) para HMAC-SHA256. */
    @Bean
    SecretKey chaveJwt(PropriedadesSol props) {
        String chave = props.chaveJwt();
        if (chave == null || chave.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new ConfiguracaoFaltando("A chave do JWT (sol.jwt.chave) está ausente ou tem menos de 32 caracteres.",
                    "No computador, rode api/configurar.ps1. Na VPS, defina SOL_JWT_CHAVE em /etc/sol-api/sol-api.env.");
        }
        return new SecretKeySpec(chave.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtEncoder codificadorJwt(SecretKey chave) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chave));
    }

    @Bean
    JwtDecoder decodificadorJwt(SecretKey chave) {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        decodificador.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ofSeconds(30)),
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, Objects::nonNull),
                new JwtIssuerValidator(TokenService.EMISSOR),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD, aud -> aud != null && aud.contains(TokenService.PUBLICO))));
        return decodificador;
    }
}
