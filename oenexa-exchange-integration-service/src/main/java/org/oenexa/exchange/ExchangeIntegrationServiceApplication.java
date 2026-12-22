package org.oenexa.exchange;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ExchangeIntegrationServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ExchangeIntegrationServiceApplication.class, args);
    }
}
