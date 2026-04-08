package ru.romanov.chaos.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = "ru.romanov.chaos")
@EntityScan(basePackages = "ru.romanov.chaos.db.entity")
@EnableJpaRepositories(basePackages = "ru.romanov.chaos.db.repository")
public class ChaosApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChaosApiApplication.class, args);
    }

}
