package io.reconflow.matching.integration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "services.import")
public record ImportClientProperties(String baseUrl) {
}
