package br.com.sol.api.excursao;

import java.math.BigDecimal;
import java.util.List;

/**
 * O que a API pública devolve. Só tem campos liberados para o cliente:
 * custo, fornecedor, contatos, vagas e observações internas não existem aqui,
 * então não há como vazarem por engano.
 */
public record ExcursaoPublica(
        String id, String tipo, String titulo, String subtitulo, String epoca, String duracao,
        BigDecimal preco, Integer criancaPct, String criancaLabel, Integer sinalPct, String selo,
        String foto, String fotoAlt, List<List<String>> roteiro, List<String> inclui, List<String> embarques,
        String nota, String situacao) {

    public static ExcursaoPublica de(Excursao x) {
        return new ExcursaoPublica(
                x.getId(), x.getTipo(), x.getTitulo(), x.getSubtitulo(), x.getEpoca(), x.getDuracao(),
                Dinheiro.paraJson(x.getPreco()), x.getCriancaPct(), x.getCriancaLabel(), x.getSinalPct(), x.getSelo(),
                x.getFoto(), x.getFotoAlt(),
                x.getRoteiro().stream().map(r -> List.of(r.getQuando(), r.getDescricao())).toList(),
                List.copyOf(x.getInclui()), List.copyOf(x.getEmbarques()), x.getNota(), x.situacao());
    }
}
