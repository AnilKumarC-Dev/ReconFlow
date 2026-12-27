package io.reconflow.run.integration;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.DashboardSummaryResponse;
import io.reconflow.contracts.ExceptionSuggestionResponse;

import org.springframework.web.client.RestClient.Builder;;

@Component
public class AnalysisServiceClient {

    private final RestClient restClient;
    private Builder builder = RestClient.builder();

    public AnalysisServiceClient( AnalysisServiceClientProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    public DashboardSummaryResponse getDashboard() {
        try {
            DashboardSummaryResponse response = restClient.get()
                    .uri("/internal/analysis/dashboard")
                    .retrieve()
                    .body(DashboardSummaryResponse.class);
            if (response == null) {
                throw badGateway("The analysis service returned an empty dashboard response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The analysis service returned an unreadable dashboard response.", exception);
        }
    }

    public ExceptionSuggestionResponse getSuggestions(UUID exceptionId) {
        try {
            ExceptionSuggestionResponse response = restClient.get()
                    .uri("/internal/analysis/exceptions/{exceptionId}/suggestions", exceptionId)
                    .retrieve()
                    .body(ExceptionSuggestionResponse.class);
            if (response == null) {
                throw badGateway("The analysis service returned an empty suggestions response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The analysis service returned an unreadable suggestions response.", exception);
        }
    }

    private ResponseStatusException upstreamFailure(RestClientResponseException exception) {
        if (exception.getStatusCode().is4xxClientError()) {
            return new ResponseStatusException(
                    exception.getStatusCode(),
                    "The analysis service rejected the request.",
                    exception);
        }
        return badGateway("The analysis service could not complete the request.", exception);
    }

    private ResponseStatusException unavailable(Exception cause) {
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The analysis service is unavailable. Try again shortly.",
                cause);
    }

    private ResponseStatusException badGateway(String message, Exception cause) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message, cause);
    }

    private ResponseStatusException badGateway(String message) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
    }
}
