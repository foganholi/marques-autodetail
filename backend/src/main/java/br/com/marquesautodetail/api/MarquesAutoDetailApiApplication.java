package br.com.marquesautodetail.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Inicia a API Spring Boot e habilita a descoberta dos controladores, serviços e repositórios do
 * projeto.
 */
@SpringBootApplication
public class MarquesAutoDetailApiApplication {
  public static void main(String[] args) {
    SpringApplication.run(MarquesAutoDetailApiApplication.class, args);
  }
}
