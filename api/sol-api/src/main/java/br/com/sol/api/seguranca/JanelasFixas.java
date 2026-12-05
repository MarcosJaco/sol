package br.com.sol.api.seguranca;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Contador de requisições por janela de 1 minuto (limite de taxa em memória).
 * Cada chave (ex.: "geral:IP", "login:IP") tem sua janela; ao passar do limite, o pedido é recusado até a janela virar.
 */
@Component
public class JanelasFixas {

    static final long JANELA_MS = 60_000;

    private record Janela(long inicio, int contagem) {}

    public record Resultado(boolean permitido, long segundosParaLiberar) {}

    private final ConcurrentMap<String, Janela> janelas = new ConcurrentHashMap<>();

    public Resultado registrar(String chave, int limite) {
        long agora = System.currentTimeMillis();
        Janela j = janelas.compute(chave, (k, atual) ->
                atual == null || agora - atual.inicio() >= JANELA_MS
                        ? new Janela(agora, 1)
                        : new Janela(atual.inicio(), atual.contagem() + 1));
        long restante = Math.max(1, (j.inicio() + JANELA_MS - agora + 999) / 1000);
        return new Resultado(j.contagem() <= limite, restante);
    }

    /** Apaga janelas vencidas, para a memória não crescer com IPs que já foram embora. */
    @Scheduled(fixedRate = JANELA_MS)
    void limpar() {
        long agora = System.currentTimeMillis();
        janelas.values().removeIf(j -> agora - j.inicio() >= JANELA_MS);
    }
}
