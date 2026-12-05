package br.com.sol.api.publico;

import static br.com.sol.api.excursao.Dinheiro.arredondar;
import static br.com.sol.api.excursao.Dinheiro.paraJson;

import br.com.sol.api.erro.ErroApi;
import br.com.sol.api.excursao.Excursao;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Conta do orçamento: preço de adulto e de criança, total e sinal. Feita no servidor, com BigDecimal. */
public final class Orcamento {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private Orcamento() {}

    public static OrcamentoResposta calcular(Excursao x, int adultos, int criancas, String embarque) {
        BigDecimal preco = x.getPreco();
        if (preco == null) {
            throw new ErroApi(422, "Excursão sob consulta: fale com a Solange para saber o valor.");
        }
        if (criancas > 0 && x.getCriancaPct() == null) {
            throw ErroApi.validacao("criancas", "Esta excursão não tem preço de criança.");
        }
        if (embarque != null && !x.getEmbarques().contains(embarque)) {
            throw ErroApi.validacao("embarque", x.getEmbarques().isEmpty()
                    ? "Esta excursão não tem local de embarque para escolher."
                    : "Locais de embarque: " + String.join(", ", x.getEmbarques()) + ".");
        }
        if ("esgotada".equals(x.situacao())) {
            throw new ErroApi(409, "Excursão esgotada.");
        }

        BigDecimal precoCrianca = x.getCriancaPct() == null ? null
                : preco.multiply(BigDecimal.valueOf(100 - x.getCriancaPct())).divide(CEM, 2, RoundingMode.HALF_UP);
        BigDecimal total = arredondar(preco.multiply(BigDecimal.valueOf(adultos))
                .add(precoCrianca == null ? BigDecimal.ZERO : precoCrianca.multiply(BigDecimal.valueOf(criancas))));
        BigDecimal sinal = x.getSinalPct() == null ? null
                : total.multiply(BigDecimal.valueOf(x.getSinalPct())).divide(CEM, 2, RoundingMode.HALF_UP);
        String local = embarque != null ? embarque : x.getEmbarques().stream().findFirst().orElse(null);

        return new OrcamentoResposta(x.getId(), x.getTitulo(), adultos, criancas, local,
                paraJson(preco), paraJson(precoCrianca), paraJson(total), x.getSinalPct(), paraJson(sinal));
    }
}
