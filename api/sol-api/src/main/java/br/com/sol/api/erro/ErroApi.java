package br.com.sol.api.erro;

import java.util.List;
import java.util.Map;

/** Erro previsto que vira resposta HTTP (404, 409, 422, 400 com a lista de campos inválidos...). */
public class ErroApi extends RuntimeException {

    private final int status;
    private final Map<String, List<String>> erros;

    public ErroApi(int status, String titulo) {
        this(status, titulo, null);
    }

    private ErroApi(int status, String titulo, Map<String, List<String>> erros) {
        super(titulo, null, false, false);   // sem stack trace: é um resultado esperado, não uma falha
        this.status = status;
        this.erros = erros;
    }

    public static ErroApi validacao(Map<String, List<String>> erros) {
        return new ErroApi(400, "Dados inválidos.", Map.copyOf(erros));
    }

    public static ErroApi validacao(String campo, String mensagem) {
        return validacao(Map.of(campo, List.of(mensagem)));
    }

    public static ErroApi naoEncontrada() {
        return new ErroApi(404, "Excursão não encontrada.");
    }

    public Problema problema() {
        return new Problema(getMessage(), status, erros);
    }

    public int status() {
        return status;
    }
}
