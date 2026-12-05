package br.com.sol.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Servidor da Sol Volta ao Mundo: guarda as excursões no PostgreSQL, responde às consultas
 * do site, do painel da Solange e do cliente de terminal, e serve os arquivos do site.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class SolApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(SolApiApplication.class, args);
    }
}
