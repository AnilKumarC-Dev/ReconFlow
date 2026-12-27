package io.reconflow.analysis.integration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "services")
public record AnalysisServiceProperties(
        Endpoint run,
        Endpoint exception) {

    public record Endpoint(String baseUrl) {
    }
}
