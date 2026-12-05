package br.com.sol.api.admin;

import java.time.Instant;

public record LoginResposta(String token, Instant expiraEm, String usuario) {}
