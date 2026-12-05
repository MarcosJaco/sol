package br.com.sol.cli;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Formato das respostas do servidor (JSON em camelCase). */
final class Modelos {

    private Modelos() {}

    record Excursao(String id, String tipo, String titulo, String subtitulo, String epoca, String duracao,
                    BigDecimal preco, Integer criancaPct, String criancaLabel, Integer sinalPct,
                    List<List<String>> roteiro, List<String> inclui, List<String> embarques,
                    String nota, String situacao) {
        List<List<String>> etapas() { return roteiro == null ? List.of() : roteiro; }
        List<String> locais() { return embarques == null ? List.of() : embarques; }
        List<String> itens() { return inclui == null ? List.of() : inclui; }
    }

    record Orcamento(String excursaoId, String titulo, int adultos, int criancas, String embarque,
                     BigDecimal precoAdulto, BigDecimal precoCrianca, BigDecimal total,
                     Integer sinalPct, BigDecimal sinal) {}

    record Login(String token, Instant expiraEm, String usuario) {}

    record Interna(String id, String titulo, String tipo, boolean ativa, BigDecimal preco,
                   BigDecimal custoPorPessoa, BigDecimal margemPorPessoa, String fornecedor,
                   String contatoFornecedor, Integer vagasTotais, int vagasReservadas,
                   String situacao, String observacoesInternas) {}

    record Problema(String title, Integer status, Map<String, List<String>> errors) {}
}
