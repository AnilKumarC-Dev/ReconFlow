package io.reconflow.analysis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import io.reconflow.analysis.integration.AnalysisServiceProperties;

@SpringBootApplication
@EntityScan(basePackages = "io.reconflow")
@EnableJpaRepositories(basePackages = "io.reconflow")
@EnableConfigurationProperties(AnalysisServiceProperties.class)
public class AnalysisServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnalysisServiceApplication.class, args);
    }
}
