package br.com.sol.api.publico;

import java.math.BigDecimal;

public record OrcamentoResposta(
        String excursaoId, String titulo, int adultos, int criancas, String embarque,
        BigDecimal precoAdulto, BigDecimal precoCrianca, BigDecimal total, Integer sinalPct, BigDecimal sinal) {}
