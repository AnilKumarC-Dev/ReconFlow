package io.reconflow.reporting;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import io.reconflow.reporting.integration.RunServiceProperties;

@SpringBootApplication
@EntityScan(basePackages = "io.reconflow")
@EnableJpaRepositories(basePackages = "io.reconflow")
@EnableConfigurationProperties(RunServiceProperties.class)
public class ReportingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReportingServiceApplication.class, args);
    }
}
