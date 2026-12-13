package com.bigbank.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = "com.bigbank")
@ConfigurationPropertiesScan("com.bigbank")
@EntityScan("com.bigbank.infrastructure.persistence.jpa.entity")
@EnableJpaRepositories("com.bigbank.infrastructure.persistence.jpa.repository")
public class BigBankApplication {

    public static void main(String[] args) {
        SpringApplication.run(BigBankApplication.class, args);
    }
}
