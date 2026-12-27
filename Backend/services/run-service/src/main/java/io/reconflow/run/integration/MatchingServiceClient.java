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

import io.reconflow.contracts.MatchExecutionRequest;
import io.reconflow.contracts.MatchExecutionResponse;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.PageResponse;

import org.springframework.web.client.RestClient.Builder;;

@Component
public class MatchingServiceClient {

    private final RestClient restClient;
    private Builder builder = RestClient.builder();

    public MatchingServiceClient(MatchingServiceClientProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    public MatchExecutionResponse execute(UUID runId, MatchExecutionRequest request) {
        try {
            MatchExecutionResponse response = restClient.post()
                    .uri("/internal/runs/{runId}/execute", runId)
                    .body(request)
                    .retrieve()
                    .body(MatchExecutionResponse.class);
            if (response == null) {
                throw badGateway("The matching service returned an empty execution response.");
            }
            if (response.recordCount() < 0
                    || response.matchedCount() < 0
                    || response.exceptionCount() < 0
                    || response.matchedCount() > response.recordCount()
                    || response.exceptionCount() != response.recordCount() - response.matchedCount()) {
                throw badGateway("The matching service returned inconsistent result counts.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw badGateway("The matching service could not complete this run.", exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The matching service returned an unreadable execution response.", exception);
        }
    }

    public PageResponse<MatchResultResponse> getResults(UUID runId, int page, int size) {
        try {
            PageResponse<MatchResultResponse> response = restClient.get()
                    .uri("/internal/runs/{runId}/results?page={page}&size={size}", runId, page, size)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (response == null) {
                throw badGateway("The matching service returned an empty results response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw badGateway("The matching service could not provide run results.", exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The matching service returned an unreadable results response.", exception);
        }
    }

    private ResponseStatusException unavailable(Exception cause) {
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The matching service is unavailable. Try again shortly.",
                cause);
    }

    private ResponseStatusException badGateway(String message, Exception cause) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message, cause);
    }

    private ResponseStatusException badGateway(String message) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
    }
}
