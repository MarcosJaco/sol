package br.com.sol.api.site;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Site (cliente web): só as pastas públicas são servidas. O código do servidor, o .git, o README
 * e qualquer outro arquivo do repositório ficam inacessíveis.
 */
@Configuration
public class SiteConfig implements WebMvcConfigurer {

    static final List<String> PASTAS_PUBLICAS = List.of("css", "js", "assets", "painel");

    private final PastaDoSite site;

    public SiteConfig(PastaDoSite site) {
        this.site = site;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registro) {
        for (String pasta : PASTAS_PUBLICAS) {
            Path caminho = site.arquivo(pasta);
            if (Files.isDirectory(caminho)) {
                registro.addResourceHandler("/" + pasta + "/**").addResourceLocations(caminho.toUri().toString());
            }
        }
    }
}
