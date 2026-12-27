package io.reconflow.exceptions;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import io.reconflow.exceptions.integration.MatchingClientProperties;

@SpringBootApplication
@EntityScan(basePackages = "io.reconflow")
@EnableJpaRepositories(basePackages = "io.reconflow")
@EnableConfigurationProperties(MatchingClientProperties.class)
public class ExceptionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExceptionServiceApplication.class, args);
    }
}
