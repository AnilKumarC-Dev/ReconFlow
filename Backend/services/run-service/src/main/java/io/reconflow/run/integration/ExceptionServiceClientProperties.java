package io.reconflow.run.integration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "services.exception")
public record ExceptionServiceClientProperties(String baseUrl) {
}
