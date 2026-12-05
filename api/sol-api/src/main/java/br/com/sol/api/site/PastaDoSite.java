package br.com.sol.api.site;

import br.com.sol.api.config.ConfiguracaoFaltando;
import br.com.sol.api.config.PropriedadesSol;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Pasta do site (index.html, css, js, assets, painel, data). */
@Component
public class PastaDoSite {

    private static final Logger log = LoggerFactory.getLogger(PastaDoSite.class);

    private final Path raiz;

    public PastaDoSite(PropriedadesSol props) {
        this.raiz = encontrar(props.raizSite());
        log.info("Site servido a partir de {}", raiz);
    }

    public Path raiz() {
        return raiz;
    }

    public Path arquivo(String relativo) {
        return raiz.resolve(relativo);
    }

    /** Usa sol.site.raiz; se estiver vazio, procura o site a partir da pasta atual, subindo até 3 níveis. */
    static Path encontrar(String configurada) {
        if (configurada != null && !configurada.isBlank()) {
            Path p = Path.of(configurada).toAbsolutePath().normalize();
            if (!Files.isRegularFile(p.resolve("index.html"))) {
                throw new ConfiguracaoFaltando("sol.site.raiz aponta para " + p + ", que não tem index.html.",
                        "Corrija o caminho (na VPS: SOL_SITE_RAIZ=/var/www/sol).");
            }
            return p;
        }
        Path atual = Path.of("").toAbsolutePath();
        for (int i = 0; i < 4 && atual != null; i++, atual = atual.getParent()) {
            if (Files.isRegularFile(atual.resolve("index.html")) && Files.isRegularFile(atual.resolve("data/excursoes.json"))) {
                return atual.normalize();
            }
        }
        throw new ConfiguracaoFaltando("Pasta do site não encontrada a partir de " + Path.of("").toAbsolutePath() + ".",
                "Rode o servidor de dentro do repositório ou defina sol.site.raiz (variável SOL_SITE_RAIZ).");
    }
}
