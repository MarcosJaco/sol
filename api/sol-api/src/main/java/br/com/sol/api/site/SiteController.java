package br.com.sol.api.site;

import java.net.URI;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Página inicial e painel. */
@Controller
public class SiteController {

    private static final MediaType HTML = MediaType.parseMediaType("text/html;charset=UTF-8");

    private final PastaDoSite site;

    public SiteController(PastaDoSite site) {
        this.site = site;
    }

    @GetMapping("/")
    public ResponseEntity<Resource> inicio() {
        return pagina("index.html");
    }

    @GetMapping("/index.html")
    public ResponseEntity<Void> semIndex() {
        return redirecionar("/");
    }

    /**
     * Painel da Solange. A página é pública, mas sem login não mostra nem altera nada,
     * porque os dados vêm da parte protegida da API.
     */
    @GetMapping("/painel")
    public ResponseEntity<Void> painelSemBarra() {
        return redirecionar("/painel/");
    }

    @GetMapping("/painel/")
    public ResponseEntity<Resource> painel() {
        return pagina("painel/index.html");
    }

    private ResponseEntity<Resource> pagina(String arquivo) {
        return ResponseEntity.ok().contentType(HTML).body(new FileSystemResource(site.arquivo(arquivo)));
    }

    private static ResponseEntity<Void> redirecionar(String destino) {
        return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY).location(URI.create(destino)).build();
    }
}
