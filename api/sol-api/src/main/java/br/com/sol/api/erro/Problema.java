package br.com.sol.api.erro;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;

/**
 * Corpo de toda resposta de erro (formato "problem details", RFC 9457):
 * { "title": "...", "status": 400, "errors": { "campo": ["mensagem"] } }.
 * O site, o painel e o cliente de terminal leem "title" e "errors".
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Problema(String title, int status, Map<String, List<String>> errors) {

    public static final String TIPO = "application/problem+json";

    public Problema(String title, int status) {
        this(title, status, null);
    }
}
