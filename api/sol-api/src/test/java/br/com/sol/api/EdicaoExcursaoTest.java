package br.com.sol.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.sol.api.admin.EdicaoExcursao;
import br.com.sol.api.erro.ErroApi;
import br.com.sol.api.excursao.Excursao;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class EdicaoExcursaoTest {

    private final ObjectMapper json = new ObjectMapper();

    private JsonNode corpo(String texto) throws Exception {
        return json.readTree(texto);
    }

    private static Excursao excursao() {
        Excursao x = new Excursao("fatima", "bate-e-volta", "Fátima");
        x.setPreco(new BigDecimal("35.00"));
        x.setFornecedor("Autocarro");
        return x;
    }

    @Test
    void campoAusenteNaoMudaENullApaga() throws Exception {
        Excursao x = excursao();
        EdicaoExcursao.aplicar(x, corpo("{\"preco\": null, \"vagasTotais\": 40, \"vagasReservadas\": 38}"));
        assertThat(x.getPreco()).isNull();
        assertThat(x.getFornecedor()).isEqualTo("Autocarro");
        assertThat(x.situacao()).isEqualTo("ultimos-lugares");
    }

    @Test
    void campoNaoEditavelRecusaTudoSemAlterarNada() throws Exception {
        Excursao x = excursao();
        assertThatThrownBy(() -> EdicaoExcursao.aplicar(x, corpo("{\"titulo\": \"Hackeado\", \"preco\": 1}")))
                .isInstanceOf(ErroApi.class);
        assertThat(x.getTitulo()).isEqualTo("Fátima");
        assertThat(x.getPreco()).isEqualByComparingTo("35");
    }

    @Test
    void reservadasNaoPassamDoTotal() throws Exception {
        Excursao x = excursao();
        assertThatThrownBy(() -> EdicaoExcursao.aplicar(x, corpo("{\"vagasTotais\": 10, \"vagasReservadas\": 11}")))
                .isInstanceOf(ErroApi.class);
        assertThat(x.getVagasTotais()).isNull();
    }

    @Test
    void tiposErradosSaoRecusados() throws Exception {
        for (String c : new String[] {"{\"preco\": \"10\"}", "{\"preco\": -1}", "{\"vagasTotais\": 2.5}",
                "{\"vagasReservadas\": null}", "{\"ativa\": \"sim\"}", "{\"fornecedor\": 5}", "{}", "[]"}) {
            assertThatThrownBy(() -> EdicaoExcursao.aplicar(excursao(), corpo(c))).as(c).isInstanceOf(ErroApi.class);
        }
    }

    @Test
    void textoEmBrancoViraVazioEOutroTextoEAparado() throws Exception {
        Excursao x = excursao();
        EdicaoExcursao.aplicar(x, corpo("{\"fornecedor\": \"   \", \"observacoesInternas\": \"  ligar segunda  \"}"));
        assertThat(x.getFornecedor()).isNull();
        assertThat(x.getObservacoesInternas()).isEqualTo("ligar segunda");
    }
}
