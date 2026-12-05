package br.com.sol.api.excursao;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Valores em euros: duas casas, arredondamento comercial (0,005 sobe). */
public final class Dinheiro {

    private Dinheiro() {}

    public static BigDecimal arredondar(BigDecimal valor) {
        return valor == null ? null : valor.setScale(2, RoundingMode.HALF_UP);
    }

    /** Para o JSON: 330.00 vira 330 e 412.50 vira 412.5. */
    public static BigDecimal paraJson(BigDecimal valor) {
        return valor == null ? null : valor.stripTrailingZeros();
    }
}
