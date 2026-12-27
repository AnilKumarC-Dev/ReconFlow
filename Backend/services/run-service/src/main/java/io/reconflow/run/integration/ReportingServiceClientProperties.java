package io.reconflow.run.integration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "services.reporting")
public record ReportingServiceClientProperties(String baseUrl) {
}
