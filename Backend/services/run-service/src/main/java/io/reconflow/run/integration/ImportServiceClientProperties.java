package io.reconflow.run.integration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "services.import")
public record ImportServiceClientProperties(String baseUrl) {
}
