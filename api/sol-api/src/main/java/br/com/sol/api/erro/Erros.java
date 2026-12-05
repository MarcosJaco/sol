package br.com.sol.api.erro;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Junta os erros de validação para devolver todos de uma vez, campo por campo. */
public final class Erros {

    private final Map<String, List<String>> porCampo = new LinkedHashMap<>();

    public void add(String campo, String mensagem) {
        porCampo.put(campo, List.of(mensagem));
    }

    public boolean tem(String campo) {
        return porCampo.containsKey(campo);
    }

    public boolean vazio() {
        return porCampo.isEmpty();
    }

    /** Se houver algum erro, interrompe com 400 e a lista completa. */
    public void lancarSeHouver() {
        if (!porCampo.isEmpty()) throw ErroApi.validacao(porCampo);
    }
}
