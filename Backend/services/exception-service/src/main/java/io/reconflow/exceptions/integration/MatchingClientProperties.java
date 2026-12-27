package io.reconflow.exceptions.integration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "services.matching")
public record MatchingClientProperties(String baseUrl) {
}
