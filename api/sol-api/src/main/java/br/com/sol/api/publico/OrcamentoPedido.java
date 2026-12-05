package br.com.sol.api.publico;

/** Corpo de POST /api/orcamento. */
public record OrcamentoPedido(String excursaoId, Integer adultos, Integer criancas, String embarque) {}
