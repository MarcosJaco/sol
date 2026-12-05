package br.com.sol.api.config;

import java.sql.SQLException;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.core.env.Environment;

/**
 * Quando o servidor não consegue subir, troca o stack trace por uma explicação curta
 * do que faltou e do que fazer. Registrada em META-INF/spring.factories.
 */
public class ExplicacaoDeFalhas implements FailureAnalyzer {

    private static final String CONFIGURAR = "Rode uma vez, na pasta do projeto: powershell -ExecutionPolicy Bypass -File api\\configurar.ps1";

    private final Environment ambiente;

    public ExplicacaoDeFalhas(Environment ambiente) {
        this.ambiente = ambiente;
    }

    @Override
    public FailureAnalysis analyze(Throwable falha) {
        for (Throwable t = falha; t != null; t = t.getCause()) {
            if (t instanceof ConfiguracaoFaltando c) {
                return new FailureAnalysis(c.getMessage(), c.acao(), falha);
            }
            if (String.valueOf(t.getMessage()).contains("certificado-local.p12")) {
                return new FailureAnalysis("O certificado HTTPS local (~/.sol-api/certificado-local.p12) não foi encontrado ou não abriu.",
                        CONFIGURAR, falha);
            }
            if (t instanceof SQLException sql && sql.getSQLState() != null
                    && (sql.getSQLState().startsWith("08") || sql.getSQLState().startsWith("28") || sql.getSQLState().equals("3D000"))) {
                return new FailureAnalysis(
                        "Não foi possível conectar ao PostgreSQL em " + ambiente.getProperty("spring.datasource.url")
                                + " com o usuário '" + ambiente.getProperty("spring.datasource.username") + "': " + sql.getMessage(),
                        "Confira se o serviço do PostgreSQL está rodando e se a senha do banco está configurada. " + CONFIGURAR,
                        falha);
            }
        }
        return null;
    }
}
