package br.com.sol.api.admin;

import br.com.sol.api.erro.ErroApi;
import br.com.sol.api.erro.Erros;
import br.com.sol.api.excursao.Dinheiro;
import br.com.sol.api.excursao.Excursao;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Aplica um PATCH no estilo "JSON merge patch": campo ausente = não muda; campo com null = apaga.
 * Ex.: { "preco": null } deixa a excursão "sob consulta"; { "vagasTotais": null } desliga o controle de vagas.
 *
 * Tudo é validado antes de mexer na excursão: se um campo estiver errado, nada é alterado.
 */
public final class EdicaoExcursao {

    /** Campos que a Solange pode editar. Qualquer outro (id, título, foto...) é recusado ("mass assignment"). */
    public static final List<String> EDITAVEIS = List.of(
            "preco", "custoPorPessoa", "fornecedor", "contatoFornecedor",
            "vagasTotais", "vagasReservadas", "ativa", "observacoesInternas");

    private static final BigDecimal VALOR_MAXIMO = BigDecimal.valueOf(100_000);

    /** Valor lido do JSON: "presente" diferencia campo ausente de campo enviado como null. */
    private record Campo<T>(boolean presente, T valor) {
        static <T> Campo<T> ausente() { return new Campo<>(false, null); }
        static <T> Campo<T> com(T valor) { return new Campo<>(true, valor); }
    }

    private EdicaoExcursao() {}

    /** Valida e aplica. Devolve os nomes dos campos alterados (para o log). */
    public static List<String> aplicar(Excursao x, JsonNode corpo) {
        if (corpo == null || !corpo.isObject() || corpo.isEmpty()) {
            throw new ErroApi(400, "Envie os campos a alterar em JSON.");
        }
        Erros erros = new Erros();
        List<String> campos = new ArrayList<>();
        corpo.fieldNames().forEachRemaining(campos::add);
        for (String c : campos) {
            if (!EDITAVEIS.contains(c)) erros.add(c, "Campo não editável.");
        }

        Campo<BigDecimal> preco = decimal(corpo, "preco", erros, "Preço de 0 a 100 000 €, ou vazio para 'sob consulta'.");
        Campo<BigDecimal> custo = decimal(corpo, "custoPorPessoa", erros, "Custo de 0 a 100 000 €, ou vazio.");
        Campo<String> fornecedor = texto(corpo, "fornecedor", 120, erros);
        Campo<String> contato = texto(corpo, "contatoFornecedor", 80, erros);
        Campo<String> observacoes = texto(corpo, "observacoesInternas", 500, erros);
        Campo<Integer> total = inteiro(corpo, "vagasTotais", 1, true, erros, "Vagas de 1 a 1000, ou vazio para não controlar.");
        Campo<Integer> reservadas = inteiro(corpo, "vagasReservadas", 0, false, erros, "Reservadas de 0 a 1000.");
        Campo<Boolean> ativa = booleano(corpo, "ativa", erros);

        Integer totalFinal = total.presente() && !erros.tem("vagasTotais") ? total.valor() : x.getVagasTotais();
        int reservadasFinal = reservadas.presente() && !erros.tem("vagasReservadas") ? reservadas.valor() : x.getVagasReservadas();
        if (!erros.tem("vagasReservadas") && totalFinal != null && reservadasFinal > totalFinal) {
            erros.add("vagasReservadas", "Reservadas (" + reservadasFinal + ") não pode passar do total de vagas (" + totalFinal + ").");
        }
        erros.lancarSeHouver();

        if (preco.presente()) x.setPreco(preco.valor());
        if (custo.presente()) x.setCustoPorPessoa(custo.valor());
        if (fornecedor.presente()) x.setFornecedor(fornecedor.valor());
        if (contato.presente()) x.setContatoFornecedor(contato.valor());
        if (observacoes.presente()) x.setObservacoesInternas(observacoes.valor());
        if (total.presente()) x.setVagasTotais(total.valor());
        if (reservadas.presente()) x.setVagasReservadas(reservadas.valor());
        if (ativa.presente()) x.setAtiva(ativa.valor());
        x.setAtualizadaEm(Instant.now());
        return campos;
    }

    // ---- leitura segura dos campos ----

    private static Campo<BigDecimal> decimal(JsonNode corpo, String nome, Erros erros, String mensagem) {
        if (!corpo.has(nome)) return Campo.ausente();
        JsonNode n = corpo.get(nome);
        if (n.isNull()) return Campo.com(null);
        if (n.isNumber()) {
            BigDecimal v = Dinheiro.arredondar(n.decimalValue());
            if (v.signum() >= 0 && v.compareTo(VALOR_MAXIMO) <= 0) return Campo.com(v);
        }
        erros.add(nome, mensagem);
        return Campo.ausente();
    }

    private static Campo<Integer> inteiro(JsonNode corpo, String nome, int minimo, boolean aceitaNulo, Erros erros, String mensagem) {
        if (!corpo.has(nome)) return Campo.ausente();
        JsonNode n = corpo.get(nome);
        if (n.isNull() && aceitaNulo) return Campo.com(null);
        if (n.isIntegralNumber() && n.canConvertToInt() && n.intValue() >= minimo && n.intValue() <= 1000) {
            return Campo.com(n.intValue());
        }
        erros.add(nome, mensagem);
        return Campo.ausente();
    }

    private static Campo<String> texto(JsonNode corpo, String nome, int maximo, Erros erros) {
        if (!corpo.has(nome)) return Campo.ausente();
        JsonNode n = corpo.get(nome);
        if (n.isNull()) return Campo.com(null);
        if (n.isTextual() && n.textValue().length() <= maximo) {
            String s = n.textValue();
            return Campo.com(s.isBlank() ? null : s.strip());
        }
        erros.add(nome, "Texto de até " + maximo + " caracteres.");
        return Campo.ausente();
    }

    private static Campo<Boolean> booleano(JsonNode corpo, String nome, Erros erros) {
        if (!corpo.has(nome)) return Campo.ausente();
        JsonNode n = corpo.get(nome);
        if (n.isBoolean()) return Campo.com(n.booleanValue());
        erros.add(nome, "Use true ou false.");
        return Campo.ausente();
    }
}
