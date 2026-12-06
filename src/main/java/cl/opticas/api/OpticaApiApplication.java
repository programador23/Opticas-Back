package cl.opticas.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OpticaApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(OpticaApiApplication.class, args);
    }
}
