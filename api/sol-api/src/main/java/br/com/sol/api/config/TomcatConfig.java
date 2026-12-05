package br.com.sol.api.config;

import org.apache.catalina.connector.Connector;
import org.apache.catalina.core.StandardHost;
import org.apache.catalina.valves.ErrorReportValve;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TomcatConfig {

    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> ajustesDoTomcat(PropriedadesSol props, ServerProperties servidor) {
        return fabrica -> {
            // Erro gerado pelo próprio Tomcat (ex.: URL malformada) sai sem a versão do servidor e sem detalhes.
            fabrica.addContextCustomizers(contexto -> {
                if (contexto.getParent() instanceof StandardHost host) {
                    ErrorReportValve semDetalhes = new ErrorReportValve();
                    semDetalhes.setShowReport(false);
                    semDetalhes.setShowServerInfo(false);
                    host.getPipeline().addValve(semDetalhes);
                }
            });
            // No computador, uma porta HTTP extra (só em 127.0.0.1) para demonstrar a recusa da API sem TLS.
            boolean httpsLigado = servidor.getSsl() != null && servidor.getSsl().isEnabled();
            if (props.httpPorta() > 0 && httpsLigado) {
                Connector http = new Connector(TomcatServletWebServerFactory.DEFAULT_PROTOCOL);
                http.setPort(props.httpPorta());
                http.setProperty("address", "127.0.0.1");
                fabrica.addAdditionalTomcatConnectors(http);
            }
        };
    }
}
