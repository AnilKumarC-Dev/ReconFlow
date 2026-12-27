package io.reconflow.run;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import io.reconflow.run.integration.ImportServiceClientProperties;
import io.reconflow.run.integration.ExceptionServiceClientProperties;
import io.reconflow.run.integration.MatchingServiceClientProperties;
import io.reconflow.run.integration.ReportingServiceClientProperties;
import io.reconflow.run.integration.AnalysisServiceClientProperties;

@SpringBootApplication
@EntityScan(basePackages = "io.reconflow")
@EnableJpaRepositories(basePackages = "io.reconflow")
@EnableConfigurationProperties({
        ImportServiceClientProperties.class,
        MatchingServiceClientProperties.class,
        ExceptionServiceClientProperties.class,
        ReportingServiceClientProperties.class,
        AnalysisServiceClientProperties.class
})
public class RunServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(RunServiceApplication.class, args);
    }
}
