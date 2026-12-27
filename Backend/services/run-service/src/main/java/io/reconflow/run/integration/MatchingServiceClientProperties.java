package io.reconflow.run.integration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "services.matching")
public record MatchingServiceClientProperties(String baseUrl) {
}
