package br.com.sol.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TelaTest {

    @Test
    void quebraPorPalavrasSemPassarDaLargura() {
        List<String> partes = Tela.quebrar("Chegada a Peniche e barco para as Berlengas às 11h00", 20);
        assertTrue(partes.stream().allMatch(p -> p.length() <= 20), partes.toString());
        assertEquals("Chegada a Peniche e barco para as Berlengas às 11h00", String.join(" ", partes));
    }

    @Test
    void respeitaQuebrasDeLinhaECortaPalavraGigante() {
        assertEquals(List.of("Fátima", "Dia da Mãe"), Tela.quebrar("Fátima\nDia da Mãe", 30));
        assertEquals(List.of("abcde", "fgh"), Tela.quebrar("abcdefgh", 5));
    }

    @Test
    void larguraVisivelIgnoraCores() {
        assertEquals(6, Tela.visivel("\u001B[1mFátima\u001B[0m"));
    }
}
