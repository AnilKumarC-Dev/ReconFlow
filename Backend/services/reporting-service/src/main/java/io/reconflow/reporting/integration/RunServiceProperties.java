package io.reconflow.reporting.integration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "services.run")
public record RunServiceProperties(String baseUrl) {
}
