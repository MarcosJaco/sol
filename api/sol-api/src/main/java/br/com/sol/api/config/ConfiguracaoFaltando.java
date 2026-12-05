package br.com.sol.api.config;

/** Falta algo para o servidor subir (segredo, certificado, pasta do site). Mostrada sem stack trace. */
public class ConfiguracaoFaltando extends IllegalStateException {

    private final String acao;

    public ConfiguracaoFaltando(String descricao, String acao) {
        super(descricao);
        this.acao = acao;
    }

    public String acao() {
        return acao;
    }
}
