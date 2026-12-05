package br.com.sol.api;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.sol.api.excursao.Excursao;
import br.com.sol.api.seguranca.Caminhos;
import br.com.sol.api.seguranca.JanelasFixas;
import br.com.sol.api.seguranca.VersaoDaSenha;
import org.junit.jupiter.api.Test;

class SegurancaUnidadeTest {

    @Test
    void logNaoAceitaQuebraDeLinha() {
        assertThat(Caminhos.paraLog("solange\nINFO falso")).isEqualTo("solange·INFO falso");
    }

    @Test
    void limitePorJanela() {
        JanelasFixas janelas = new JanelasFixas();
        for (int i = 0; i < 5; i++) assertThat(janelas.registrar("login:1.2.3.4", 5).permitido()).isTrue();
        assertThat(janelas.registrar("login:1.2.3.4", 5).permitido()).isFalse();
        assertThat(janelas.registrar("login:5.6.7.8", 5).permitido()).isTrue();   // outro IP tem a própria janela
    }

    @Test
    void versaoDaSenhaMudaQuandoOHashMuda() {
        assertThat(VersaoDaSenha.de("hash-a")).isNotEqualTo(VersaoDaSenha.de("hash-b")).hasSize(16);
    }

    @Test
    void situacaoNaoRevelaNumeros() {
        Excursao x = new Excursao("x", "bate-e-volta", "X");
        assertThat(x.situacao()).isNull();
        x.setVagasTotais(50);
        x.setVagasReservadas(44);
        assertThat(x.situacao()).isNull();
        x.setVagasReservadas(45);
        assertThat(x.situacao()).isEqualTo("ultimos-lugares");
        x.setVagasReservadas(50);
        assertThat(x.situacao()).isEqualTo("esgotada");
    }
}
