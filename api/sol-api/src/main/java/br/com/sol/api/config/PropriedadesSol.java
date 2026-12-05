package br.com.sol.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurações próprias da aplicação (prefixo "sol" no application.properties
 * ou variáveis de ambiente SOL_..., como SOL_JWT_CHAVE).
 */
@ConfigurationProperties(prefix = "sol")
public record PropriedadesSol(
        Site site,
        Jwt jwt,
        Admin admin,
        int httpPorta,      // porta HTTP extra, só no computador (0 = desligada)
        int httpsPorta,     // usada para redirecionar páginas pedidas por HTTP
        boolean hsts) {

    public record Site(String raiz) {}

    public record Jwt(String chave) {}

    public record Admin(String usuario, String senhaInicial) {}

    public String chaveJwt() {
        return jwt == null ? null : jwt.chave();
    }

    public String usuarioAdmin() {
        return admin == null || admin.usuario() == null || admin.usuario().isBlank() ? "solange" : admin.usuario();
    }

    public String senhaInicialAdmin() {
        return admin == null ? null : admin.senhaInicial();
    }

    public String raizSite() {
        return site == null ? null : site.raiz();
    }
}
