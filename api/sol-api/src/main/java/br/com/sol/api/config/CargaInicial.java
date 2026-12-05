package br.com.sol.api.config;

import br.com.sol.api.admin.Usuario;
import br.com.sol.api.admin.UsuarioRepository;
import br.com.sol.api.excursao.Dinheiro;
import br.com.sol.api.excursao.Excursao;
import br.com.sol.api.excursao.ExcursaoRepository;
import br.com.sol.api.publico.PublicoController;
import br.com.sol.api.site.PastaDoSite;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Carga inicial: importa as excursões públicas de data/excursoes.json (o arquivo que o site
 * usa quando não há servidor) e cria o login da Solange na primeira execução.
 */
@Component
public class CargaInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CargaInicial.class);

    private record Interno(BigDecimal custo, String fornecedor, String observacoes) {}

    /**
     * Dados internos de exemplo, só para demonstrar que a API pública os esconde.
     * A Solange troca pelos valores reais no painel.
     */
    private static final Map<String, Interno> INTERNOS = Map.of(
            "fatima", new Interno(new BigDecimal("22"), "Autocarro fretado (exemplo)", "Confirmar motorista 1 semana antes."),
            "berlengas", new Interno(null, "Barco Peniche (exemplo)", "Confirmar o barco quando fechar 30 pessoas."),
            "warner", new Interno(new BigDecimal("255"), "Operador Espanha (exemplo)", "Mínimo de 35 pessoas para confirmar."),
            "saara", new Interno(null, "Parceiro em Marrocos (exemplo)", "Voo à parte, cotar caso a caso."));

    private final ExcursaoRepository excursoes;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder senhas;
    private final PastaDoSite site;
    private final PropriedadesSol props;
    private final ObjectMapper json;

    public CargaInicial(ExcursaoRepository excursoes, UsuarioRepository usuarios, PasswordEncoder senhas,
                        PastaDoSite site, PropriedadesSol props, ObjectMapper json) {
        this.excursoes = excursoes;
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.site = site;
        this.props = props;
        this.json = json;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        importarExcursoes();
        criarAdministrador();
    }

    private void importarExcursoes() throws IOException {
        if (excursoes.count() > 0) return;
        Path arquivo = site.arquivo("data/excursoes.json");
        if (!Files.isRegularFile(arquivo)) {
            log.warn("Banco vazio e {} não encontrado: nenhuma excursão importada.", arquivo);
            return;
        }
        List<Excursao> novas = new ArrayList<>();
        for (JsonNode x : json.readTree(arquivo.toFile())) {
            String id = x.path("id").asText();
            String tipo = x.path("tipo").asText();
            if (!PublicoController.ID_VALIDO.matcher(id).matches() || !PublicoController.TIPOS.contains(tipo)) {
                log.warn("Excursão ignorada na carga inicial: código '{}' ou tipo '{}' inválido.", id, tipo);
                continue;
            }
            Excursao e = new Excursao(id, tipo, x.path("titulo").asText());
            e.setSubtitulo(texto(x, "subtitulo"));
            e.setEpoca(texto(x, "epoca"));
            e.setDuracao(texto(x, "duracao"));
            e.setPreco(x.path("preco").isNumber() ? Dinheiro.arredondar(x.get("preco").decimalValue()) : null);
            e.setCriancaPct(x.path("criancaPct").isInt() ? x.get("criancaPct").intValue() : null);
            e.setCriancaLabel(texto(x, "criancaLabel"));
            e.setSinalPct(x.path("sinalPct").isInt() ? x.get("sinalPct").intValue() : null);
            e.setSelo(texto(x, "selo"));
            e.setFoto(texto(x, "foto"));
            e.setFotoAlt(texto(x, "fotoAlt"));
            e.setNota(texto(x, "nota"));
            e.setInclui(lista(x, "inclui"));
            e.setEmbarques(lista(x, "embarques"));
            e.setOrdem(novas.size());
            for (JsonNode etapa : x.path("roteiro")) {
                e.adicionarEtapa(etapa.path(0).asText(), etapa.path(1).asText());
            }
            Interno interno = INTERNOS.get(id);
            if (interno != null) {
                e.setCustoPorPessoa(interno.custo());
                e.setFornecedor(interno.fornecedor());
                e.setContatoFornecedor("+351 900 000 000 (exemplo)");
                e.setObservacoesInternas(interno.observacoes());
            }
            novas.add(e);
        }
        excursoes.saveAll(novas);
        log.info("Carga inicial: {} excursões importadas de {}", novas.size(), arquivo);
    }

    private void criarAdministrador() {
        if (usuarios.count() > 0) return;
        String login = props.usuarioAdmin();
        String senha = props.senhaInicialAdmin();
        if (senha == null || senha.length() < 10) {
            log.warn("Nenhum usuário administrador: defina sol.admin.senha-inicial (mínimo 10 caracteres) e reinicie.");
            return;
        }
        usuarios.save(new Usuario(login, senhas.encode(senha)));
        log.info("Usuário administrador '{}' criado. Já pode apagar a senha inicial da configuração.", login);
    }

    private static String texto(JsonNode x, String campo) {
        JsonNode v = x.get(campo);
        return v != null && v.isTextual() ? v.textValue() : null;
    }

    private static List<String> lista(JsonNode x, String campo) {
        List<String> itens = new ArrayList<>();
        x.path(campo).forEach(v -> itens.add(v.asText()));
        return itens;
    }
}
