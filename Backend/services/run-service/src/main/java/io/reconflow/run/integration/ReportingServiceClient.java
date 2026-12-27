package io.reconflow.run.integration;

import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.PageResponse;
import io.reconflow.contracts.RunHistoryResponse;

import org.springframework.web.client.RestClient.Builder;

@Component
public class ReportingServiceClient {

    private final RestClient restClient;
    private Builder builder = RestClient.builder();

    public ReportingServiceClient(ReportingServiceClientProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    public PageResponse<RunHistoryResponse> getRunHistory(int page, int size) {
        try {
            PageResponse<RunHistoryResponse> response = restClient.get()
                    .uri("/api/reports/runs?page={page}&size={size}", page, size)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (response == null) {
                throw badGateway("The reporting service returned an empty run history response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The reporting service returned an unreadable history response.", exception);
        }
    }

    public byte[] getCsv(UUID runId) {
        try {
            byte[] response = restClient.get()
                    .uri("/api/reports/runs/{runId}/report.csv", runId)
                    .retrieve()
                    .body(byte[].class);
            if (response == null || response.length == 0) {
                throw badGateway("The reporting service returned an empty CSV report.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The reporting service returned an unreadable CSV report.", exception);
        }
    }

    private ResponseStatusException upstreamFailure(RestClientResponseException exception) {
        if (exception.getStatusCode().is4xxClientError()) {
            return new ResponseStatusException(
                    exception.getStatusCode(),
                    "The reporting service rejected the request.",
                    exception);
        }
        return badGateway("The reporting service could not complete the request.", exception);
    }

    private ResponseStatusException unavailable(Exception cause) {
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The reporting service is unavailable. Try again shortly.",
                cause);
    }

    private ResponseStatusException badGateway(String message, Exception cause) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message, cause);
    }

    private ResponseStatusException badGateway(String message) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
    }
}
