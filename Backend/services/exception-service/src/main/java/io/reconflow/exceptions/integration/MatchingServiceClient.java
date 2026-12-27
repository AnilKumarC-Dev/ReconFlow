package io.reconflow.exceptions.integration;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.MatchStatus;
import io.reconflow.contracts.PageResponse;

import org.springframework.web.client.RestClient.Builder;;

@Component
public class MatchingServiceClient {

    private static final int PAGE_SIZE = 1_000;

    private final RestClient restClient;

    private Builder builder = RestClient.builder();

    public MatchingServiceClient(MatchingClientProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    public List<MatchResultResponse> getResults(UUID runId) {
        List<MatchResultResponse> results = new ArrayList<>();
        long expectedTotal = -1;
        int page = 0;
        while (true) {
            PageResponse<MatchResultResponse> response = fetchPage(runId, page);
            if (response.page() != page || response.items() == null) {
                throw badGateway("The matching service returned an invalid results page.");
            }
            if (expectedTotal < 0) {
                expectedTotal = response.totalElements();
            } else if (response.totalElements() != expectedTotal) {
                throw badGateway("The matching service returned inconsistent result totals.");
            }

            results.addAll(response.items());
            if (results.size() > expectedTotal) {
                throw badGateway("The matching service returned more results than expected.");
            }
            if (response.last()) {
                break;
            }
            if (response.items().isEmpty() || page + 1 >= response.totalPages()) {
                throw badGateway("The matching service returned an incomplete results page.");
            }
            page++;
        }

        if (results.size() != expectedTotal) {
            throw badGateway("The matching service returned an incomplete results list.");
        }
        return List.copyOf(results);
    }

    private PageResponse<MatchResultResponse> fetchPage(UUID runId, int page) {
        try {
            PageResponse<MatchResultResponse> response = restClient.get()
                    .uri(
                            "/internal/runs/{runId}/results?status={status}&page={page}&size={size}",
                            runId,
                            MatchStatus.EXCEPTION,
                            page,
                            PAGE_SIZE)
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
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "The matching service is unavailable. Try again shortly.",
                    exception);
        } catch (RestClientException exception) {
            throw badGateway("The matching service returned an unreadable results response.", exception);
        }
    }

    private ResponseStatusException badGateway(String message) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
    }

    private ResponseStatusException badGateway(String message, Exception cause) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message, cause);
    }
}
