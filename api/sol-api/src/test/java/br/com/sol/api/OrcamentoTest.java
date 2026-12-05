package br.com.sol.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.sol.api.erro.ErroApi;
import br.com.sol.api.excursao.Excursao;
import br.com.sol.api.publico.Orcamento;
import br.com.sol.api.publico.OrcamentoResposta;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrcamentoTest {

    private static Excursao warner() {
        Excursao x = new Excursao("warner", "internacional", "Parque Warner, Madrid e Salamanca");
        x.setPreco(new BigDecimal("330.00"));
        x.setCriancaPct(50);
        x.setSinalPct(50);
        x.setEmbarques(List.of("Almada (00:10)", "Sete Rios (00:45)"));
        return x;
    }

    @Test
    void calculaTotalPrecoDeCriancaESinal() {
        OrcamentoResposta r = Orcamento.calcular(warner(), 2, 1, "Sete Rios (00:45)");
        assertThat(r.precoCrianca()).isEqualByComparingTo("165");
        assertThat(r.total()).isEqualByComparingTo("825");
        assertThat(r.sinal()).isEqualByComparingTo("412.50");
        assertThat(r.embarque()).isEqualTo("Sete Rios (00:45)");
    }

    @Test
    void semEmbarqueEscolhidoUsaOPrimeiro() {
        assertThat(Orcamento.calcular(warner(), 1, 0, null).embarque()).isEqualTo("Almada (00:10)");
    }

    @Test
    void arredondaCentavosParaCima() {
        Excursao x = warner();
        x.setPreco(new BigDecimal("33.33"));
        x.setCriancaPct(25);            // 33,33 × 0,75 = 24,9975 → 25,00
        assertThat(Orcamento.calcular(x, 0, 1, null).precoCrianca()).isEqualByComparingTo("25.00");
    }

    @Test
    void sobConsultaDa422() {
        Excursao x = warner();
        x.setPreco(null);
        assertThatThrownBy(() -> Orcamento.calcular(x, 1, 0, null))
                .isInstanceOfSatisfying(ErroApi.class, e -> assertThat(e.status()).isEqualTo(422));
    }

    @Test
    void esgotadaDa409() {
        Excursao x = warner();
        x.setVagasTotais(10);
        x.setVagasReservadas(10);
        assertThatThrownBy(() -> Orcamento.calcular(x, 1, 0, null))
                .isInstanceOfSatisfying(ErroApi.class, e -> assertThat(e.status()).isEqualTo(409));
    }

    @Test
    void criancaSemPrecoEEmbarqueInexistenteSaoRecusados() {
        Excursao x = warner();
        x.setCriancaPct(null);
        assertThatThrownBy(() -> Orcamento.calcular(x, 1, 1, null)).isInstanceOf(ErroApi.class);
        assertThatThrownBy(() -> Orcamento.calcular(warner(), 1, 0, "Porto")).isInstanceOf(ErroApi.class);
    }
}
