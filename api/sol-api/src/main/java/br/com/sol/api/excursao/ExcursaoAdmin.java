package br.com.sol.api.excursao;

import java.math.BigDecimal;
import java.time.Instant;

/** Visão completa, só para a área protegida da Solange. */
public record ExcursaoAdmin(
        String id, String titulo, String tipo, String duracao, String epoca, String foto, boolean ativa,
        BigDecimal preco, BigDecimal custoPorPessoa, BigDecimal margemPorPessoa,
        String fornecedor, String contatoFornecedor, Integer vagasTotais, int vagasReservadas,
        String situacao, String observacoesInternas, Instant atualizadaEm) {

    public static ExcursaoAdmin de(Excursao x) {
        BigDecimal margem = x.getPreco() != null && x.getCustoPorPessoa() != null
                ? x.getPreco().subtract(x.getCustoPorPessoa()) : null;
        return new ExcursaoAdmin(
                x.getId(), x.getTitulo(), x.getTipo(), x.getDuracao(), x.getEpoca(), x.getFoto(), x.isAtiva(),
                Dinheiro.paraJson(x.getPreco()), Dinheiro.paraJson(x.getCustoPorPessoa()), Dinheiro.paraJson(margem),
                x.getFornecedor(), x.getContatoFornecedor(), x.getVagasTotais(), x.getVagasReservadas(),
                x.situacao(), x.getObservacoesInternas(), x.getAtualizadaEm());
    }
}
