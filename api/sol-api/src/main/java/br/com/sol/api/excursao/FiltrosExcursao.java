package br.com.sol.api.excursao;

import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Filtros da consulta pública, montados como critérios (viram SQL com parâmetros). */
public final class FiltrosExcursao {

    private FiltrosExcursao() {}

    public static Specification<Excursao> ativas() {
        return (raiz, consulta, cb) -> cb.isTrue(raiz.get("ativa"));
    }

    public static Specification<Excursao> doTipo(String tipo) {
        return (raiz, consulta, cb) -> cb.equal(raiz.get("tipo"), tipo);
    }

    /**
     * Busca no título e no subtítulo, sem diferenciar maiúsculas.
     * Os curingas do LIKE (% e _) digitados pela pessoa são tratados como texto comum.
     */
    public static Specification<Excursao> comTexto(String busca) {
        String termo = busca.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        String padrao = "%" + termo + "%";
        return (raiz, consulta, cb) -> cb.or(
                cb.like(cb.lower(raiz.get("titulo")), padrao, '\\'),
                cb.like(cb.lower(cb.coalesce(raiz.get("subtitulo"), "")), padrao, '\\'));
    }
}
