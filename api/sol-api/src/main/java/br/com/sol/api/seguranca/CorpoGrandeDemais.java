package br.com.sol.api.seguranca;

import java.io.IOException;

/** Lançada quando um corpo sem Content-Length passa do limite enquanto está sendo lido. */
public class CorpoGrandeDemais extends IOException {

    public CorpoGrandeDemais() {
        super("Corpo da requisição maior que o limite.");
    }
}
