package io.reconflow.matching;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import io.reconflow.matching.integration.ImportClientProperties;

@SpringBootApplication
@EntityScan(basePackages = "io.reconflow")
@EnableJpaRepositories(basePackages = "io.reconflow")
@EnableConfigurationProperties(ImportClientProperties.class)
public class MatchingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MatchingServiceApplication.class, args);
    }
}
