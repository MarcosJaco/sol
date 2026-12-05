package br.com.sol.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sobe a aplicação inteira (filtros, segurança, controllers, JPA, Flyway) contra um PostgreSQL de verdade.
 * Roda quando SOL_TESTE_BANCO_URL estiver definida (o GitHub Actions cria o banco num container).
 * Cada teste roda numa transação desfeita no final, então o banco volta ao estado da carga inicial.
 */
@SpringBootTest(properties = {
        "sol.site.raiz=../..",
        "sol.jwt.chave=chave-so-para-os-testes-automatizados-0123456789",
        "sol.admin.usuario=solange",
        "sol.admin.senha-inicial=senha-dos-testes-123"})
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "SOL_TESTE_BANCO_URL", matches = ".+")
class ApiIntegracaoTest {

    private static final String SENHA = "senha-dos-testes-123";
    private static final AtomicInteger IPS = new AtomicInteger(10);

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> System.getenv("SOL_TESTE_BANCO_URL"));
        r.add("spring.datasource.username", () -> System.getenv("SOL_TESTE_BANCO_USUARIO"));
        r.add("spring.datasource.password", () -> System.getenv("SOL_TESTE_BANCO_SENHA"));
    }

    @Autowired
    MockMvc mvc;

    private final ObjectMapper json = new ObjectMapper();

    /** Cada teste usa um IP diferente, para o limite de requisições de um não afetar o outro. */
    private final String ip = "10.0.0." + IPS.incrementAndGet();

    private RequestPostProcessor https() {
        return pedido -> {
            pedido.setSecure(true);
            pedido.setScheme("https");
            pedido.setServerPort(443);
            pedido.setRemoteAddr(ip);
            return pedido;
        };
    }

    private MockHttpServletRequestBuilder comJson(MockHttpServletRequestBuilder b, String corpo) {
        return b.with(https()).contentType(MediaType.APPLICATION_JSON).content(corpo);
    }

    private String token() throws Exception {
        String resposta = mvc.perform(comJson(post("/api/admin/login"), "{\"usuario\":\"solange\",\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(resposta).get("token").asText();
    }

    @Test
    void listaPublicaNaoTemCamposInternos() throws Exception {
        String corpo = mvc.perform(get("/api/excursoes").with(https()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$[*].id", hasItem("warner")))
                .andReturn().getResponse().getContentAsString();
        assertThat(corpo).doesNotContain("custoPorPessoa", "fornecedor", "vagasTotais", "vagasReservadas", "observacoesInternas");
    }

    @Test
    void filtrosInvalidosDevolvemErroPorCampo() throws Exception {
        mvc.perform(get("/api/excursoes").param("tipo", "xpto").param("busca", "a".repeat(61)).with(https()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tipo").exists())
                .andExpect(jsonPath("$.errors.busca").exists());
    }

    @Test
    void buscaTrataCuringasComoTexto() throws Exception {
        mvc.perform(get("/api/excursoes").param("busca", "%").with(https()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/excursoes").param("busca", "BERL").with(https()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("berlengas"));
    }

    @Test
    void orcamentoCalculadoPeloServidor() throws Exception {
        mvc.perform(comJson(post("/api/orcamento"), "{\"excursaoId\":\"warner\",\"adultos\":2,\"criancas\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(825))
                .andExpect(jsonPath("$.sinal").value(412.5));
        mvc.perform(comJson(post("/api/orcamento"), "{\"excursaoId\":\"warner\",\"adultos\":\"2\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void semHttpsAApiRecusaEAsPaginasRedirecionam() throws Exception {
        mvc.perform(get("/api/excursoes")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title", containsString("HTTPS")));
        mvc.perform(get("/")).andExpect(status().isTemporaryRedirect())
                .andExpect(header().string("Location", containsString("https://")));
    }

    @Test
    void areaRestritaExigeTokenValido() throws Exception {
        mvc.perform(get("/api/admin/excursoes").with(https())).andExpect(status().isUnauthorized());
        mvc.perform(comJson(post("/api/admin/login"), "{\"usuario\":\"solange\",\"senha\":\"errada-errada\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(comJson(post("/api/admin/login"), "{\"usuario\":\"nao-existe\",\"senha\":\"errada-errada\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Usuário ou senha inválidos."));

        String t = token();
        mvc.perform(get("/api/admin/excursoes").with(https()).header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].custoPorPessoa").exists());
        mvc.perform(get("/api/admin/excursoes").with(https()).header("Authorization", "Bearer " + t + "x"))
                .andExpect(status().isUnauthorized());
        // Token esquecido numa rota pública não atrapalha.
        mvc.perform(get("/api/excursoes").with(https()).header("Authorization", "Bearer lixo"))
                .andExpect(status().isOk());
    }

    @Test
    void edicaoComCampoProibidoNaoAlteraNada() throws Exception {
        String t = token();
        mvc.perform(comJson(patch("/api/admin/excursoes/fatima"), "{\"titulo\":\"Hackeado\",\"preco\":1}")
                        .header("Authorization", "Bearer " + t))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.titulo").exists());
        mvc.perform(get("/api/excursoes/fatima").with(https()))
                .andExpect(jsonPath("$.titulo", not("Hackeado")))
                .andExpect(jsonPath("$.preco", not(1)));
    }

    @Test
    void vagasViramUltimosLugaresSemMostrarNumeros() throws Exception {
        String t = token();
        mvc.perform(comJson(patch("/api/admin/excursoes/warner"), "{\"vagasTotais\":50,\"vagasReservadas\":47}")
                        .header("Authorization", "Bearer " + t))
                .andExpect(status().isOk());
        mvc.perform(get("/api/excursoes/warner").with(https()))
                .andExpect(jsonPath("$.situacao").value("ultimos-lugares"))
                .andExpect(jsonPath("$.vagasTotais").doesNotExist());
    }

    @Test
    void trocarSenhaEncerraAsOutrasSessoes() throws Exception {
        String antigo = token();
        String resposta = mvc.perform(comJson(post("/api/admin/senha"),
                        "{\"senhaAtual\":\"" + SENHA + "\",\"novaSenha\":\"outra-senha-bem-longa\"}")
                        .header("Authorization", "Bearer " + antigo))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String novo = json.readTree(resposta).get("token").asText();

        mvc.perform(get("/api/admin/excursoes").with(https()).header("Authorization", "Bearer " + antigo))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/excursoes").with(https()).header("Authorization", "Bearer " + novo))
                .andExpect(status().isOk());
    }

    @Test
    void sextaTentativaDeLoginNoMesmoMinutoEBloqueada() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(comJson(post("/api/admin/login"), "{\"usuario\":\"solange\",\"senha\":\"forca-bruta\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(comJson(post("/api/admin/login"), "{\"usuario\":\"solange\",\"senha\":\"forca-bruta\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void soAsPastasPublicasDoSiteSaoServidas() throws Exception {
        mvc.perform(get("/").with(https()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                .andExpect(header().string("X-Frame-Options", "DENY"));
        mvc.perform(get("/painel").with(https())).andExpect(status().isMovedPermanently());
        mvc.perform(get("/painel/").with(https())).andExpect(status().isOk());
        for (String caminho : new String[] {"/README.md", "/data/excursoes.json", "/.git/config", "/api/sol-api/pom.xml"}) {
            mvc.perform(get(caminho).with(https())).andExpect(status().isNotFound());
        }
    }

    @Test
    void corpoMaiorQue64KbERecusado() throws Exception {
        mvc.perform(comJson(post("/api/orcamento"), "{\"x\":\"" + "a".repeat(70_000) + "\"}"))
                .andExpect(status().isPayloadTooLarge());
    }
}
