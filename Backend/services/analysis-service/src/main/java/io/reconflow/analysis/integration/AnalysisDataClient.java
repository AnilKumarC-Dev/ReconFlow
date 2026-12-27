package io.reconflow.analysis.integration;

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

import io.reconflow.contracts.ExceptionAnalyticsResponse;
import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.PageResponse;
import io.reconflow.contracts.RunHistoryResponse;

import org.springframework.web.client.RestClient.Builder;

@Component
public class AnalysisDataClient {

    private static final int RUN_PAGE_SIZE = 100;
    private static final int MAX_RUN_PAGES = 10;

    private final RestClient runClient;
    private final RestClient exceptionClient;

    private Builder builder = RestClient.builder();

    public AnalysisDataClient(AnalysisServiceProperties properties) {
        this.runClient = builder.clone().baseUrl(properties.run().baseUrl()).build();
        this.exceptionClient = builder.clone().baseUrl(properties.exception().baseUrl()).build();
    }

    public List<RunHistoryResponse> getRecentRuns() {
        List<RunHistoryResponse> recentRuns = new ArrayList<>();
        long expectedTotal = -1;
        int page = 0;
        while (page < MAX_RUN_PAGES) {
            PageResponse<RunHistoryResponse> response = runPage(page);
            if (response.page() != page || response.items() == null) {
                throw badGateway("The run service returned an invalid run history page.");
            }
            if (response.totalElements() < 0
                    || response.totalPages() < 0
                    || response.items().size() > RUN_PAGE_SIZE
                    || response.items().stream().anyMatch(run -> run == null || run.id() == null || run.status() == null)) {
                throw badGateway("The run service returned incomplete run history data.");
            }
            if (expectedTotal < 0) {
                expectedTotal = response.totalElements();
            } else if (response.totalElements() != expectedTotal) {
                throw badGateway("The run service returned inconsistent run history totals.");
            }
            recentRuns.addAll(response.items());
            long completedCount = recentRuns.stream()
                    .filter(run -> "COMPLETED".equals(run.status()))
                    .limit(6)
                    .count();
            if (recentRuns.size() >= 6 && completedCount >= 6) {
                return List.copyOf(recentRuns);
            }
            if (response.last()) {
                if (recentRuns.size() != expectedTotal) {
                    throw badGateway("The run service returned incomplete run history.");
                }
                return List.copyOf(recentRuns);
            }
            if (response.items().isEmpty() || page + 1 >= response.totalPages()) {
                throw badGateway("The run service returned an incomplete run history page.");
            }
            page++;
        }
        return List.copyOf(recentRuns);
    }

    public ExceptionAnalyticsResponse getExceptionAnalytics() {
        try {
            ExceptionAnalyticsResponse response = exceptionClient.get()
                    .uri("/internal/analytics")
                    .retrieve()
                    .body(ExceptionAnalyticsResponse.class);
            if (response == null || response.reasonBreakdown() == null) {
                throw badGateway("The exception service returned incomplete analytics.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception, "exception");
        } catch (ResourceAccessException exception) {
            throw unavailable("exception", exception);
        } catch (RestClientException exception) {
            throw badGateway("The exception service returned unreadable analytics.", exception);
        }
    }

    public ExceptionResponse getException(UUID exceptionId) {
        try {
            ExceptionResponse response = exceptionClient.get()
                    .uri("/internal/exceptions/{exceptionId}", exceptionId)
                    .retrieve()
                    .body(ExceptionResponse.class);
            if (response == null) {
                throw badGateway("The exception service returned an empty exception response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception, "exception");
        } catch (ResourceAccessException exception) {
            throw unavailable("exception", exception);
        } catch (RestClientException exception) {
            throw badGateway("The exception service returned an unreadable exception response.", exception);
        }
    }

    private PageResponse<RunHistoryResponse> runPage(int page) {
        try {
            PageResponse<RunHistoryResponse> response = runClient.get()
                    .uri("/api/runs?page={page}&size={size}", page, RUN_PAGE_SIZE)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (response == null) {
                throw badGateway("The run service returned an empty run history response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception, "run");
        } catch (ResourceAccessException exception) {
            throw unavailable("run", exception);
        } catch (RestClientException exception) {
            throw badGateway("The run service returned unreadable run history.", exception);
        }
    }

    private ResponseStatusException upstreamFailure(
            RestClientResponseException exception,
            String serviceName) {
        if (exception.getStatusCode().is4xxClientError()) {
            return new ResponseStatusException(
                    exception.getStatusCode(),
                    "The " + serviceName + " service rejected the analysis request.",
                    exception);
        }
        return badGateway("The " + serviceName + " service could not provide analysis data.", exception);
    }

    private ResponseStatusException unavailable(String serviceName, Exception cause) {
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The " + serviceName + " service is unavailable. Try again shortly.",
                cause);
    }

    private ResponseStatusException badGateway(String message, Exception cause) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message, cause);
    }

    private ResponseStatusException badGateway(String message) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
    }
}
