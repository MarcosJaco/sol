package br.com.sol.api.seguranca;

import br.com.sol.api.admin.Usuario;
import br.com.sol.api.admin.UsuarioRepository;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Depois que a assinatura, o emissor e a validade do token foram conferidos,
 * confere se o usuário ainda existe e se a senha não mudou desde o login.
 */
@Component
public class ConversorDeToken implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UsuarioRepository usuarios;

    public ConversorDeToken(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Usuario u = usuarios.findByLogin(jwt.getSubject())
                .orElseThrow(() -> new InvalidBearerTokenException("Usuário não existe mais."));
        if (!VersaoDaSenha.de(u.getSenhaHash()).equals(jwt.getClaimAsString("sv"))) {
            throw new InvalidBearerTokenException("A senha mudou depois deste login.");
        }
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_admin")), u.getLogin());
    }
}
