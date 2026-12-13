package com.bigbank.infrastructure;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;

import java.time.Clock;

@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan("com.bigbank.infrastructure")
public class InfrastructureTestConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
