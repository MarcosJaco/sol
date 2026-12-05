package br.com.sol.cli;

/** Erro ao falar com o servidor, com uma explicação para mostrar na tela. */
final class FalhaApi extends Exception {

    private final String detalhes;
    private final int status;

    FalhaApi(String titulo) {
        this(titulo, null, 0);
    }

    FalhaApi(String titulo, String detalhes) {
        this(titulo, detalhes, 0);
    }

    FalhaApi(String titulo, String detalhes, int status) {
        super(titulo);
        this.detalhes = detalhes;
        this.status = status;
    }

    int status() {
        return status;
    }

    void mostrar(Tela tela) {
        tela.erro(getMessage());
        if (detalhes != null && !detalhes.isBlank()) tela.cinza(detalhes);
    }
}
