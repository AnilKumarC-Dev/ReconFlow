package io.reconflow.run.integration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "services.analysis")
public record AnalysisServiceClientProperties(String baseUrl) {
}
