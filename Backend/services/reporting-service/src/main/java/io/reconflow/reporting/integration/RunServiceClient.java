package io.reconflow.reporting.integration;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.IntFunction;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.PageResponse;
import io.reconflow.contracts.RunHistoryResponse;

@Component
public class RunServiceClient {

    private static final int RUN_PAGE_SIZE = 100;
    private static final int DETAIL_PAGE_SIZE = 1_000;

    private final RestClient restClient;
    private RestClient.Builder builder = RestClient.builder();

    public RunServiceClient(RunServiceProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    public PageResponse<RunHistoryResponse> getRunHistory(int page, int size) {
        if (page < 0 || size < 1 || size > RUN_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be zero or greater and size must be between 1 and " + RUN_PAGE_SIZE + ".");
        }
        try {
            PageResponse<RunHistoryResponse> response = restClient.get()
                    .uri("/api/runs?page={page}&size={size}", page, size)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (response == null) {
                throw badGateway("The run service returned an empty run history response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The run service returned an unreadable history response.", exception);
        }
    }

    public RunHistoryResponse getRun(UUID runId) {
        try {
            RunHistoryResponse response = restClient.get()
                    .uri("/api/runs/{runId}", runId)
                    .retrieve()
                    .body(RunHistoryResponse.class);
            if (response == null) {
                throw badGateway("The run service returned an empty run response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The run service returned an unreadable run response.", exception);
        }
    }

    public List<MatchResultResponse> getResults(UUID runId) {
        return collectPages(page -> fetchResultPage(runId, page));
    }

    public List<ExceptionResponse> getExceptions(UUID runId) {
        return collectPages(page -> fetchExceptionPage(runId, page));
    }

    private PageResponse<MatchResultResponse> fetchResultPage(UUID runId, int page) {
        try {
            PageResponse<MatchResultResponse> response = restClient.get()
                    .uri(
                            "/api/runs/{runId}/results?page={page}&size={size}",
                            runId,
                            page,
                            DETAIL_PAGE_SIZE)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            return requirePage(response, "results");
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The run service returned an unreadable results response.", exception);
        }
    }

    private PageResponse<ExceptionResponse> fetchExceptionPage(UUID runId, int page) {
        try {
            PageResponse<ExceptionResponse> response = restClient.get()
                    .uri(
                            "/api/runs/{runId}/exceptions?page={page}&size={size}",
                            runId,
                            page,
                            DETAIL_PAGE_SIZE)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            return requirePage(response, "exceptions");
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The run service returned an unreadable exceptions response.", exception);
        }
    }

    private <T> List<T> collectPages(IntFunction<PageResponse<T>> fetch) {
        List<T> items = new ArrayList<>();
        long expectedTotal = -1;
        int page = 0;
        while (true) {
            PageResponse<T> response = fetch.apply(page);
            if (response.page() != page || response.items() == null) {
                throw badGateway("The run service returned an invalid report data page.");
            }
            if (expectedTotal < 0) {
                expectedTotal = response.totalElements();
            } else if (response.totalElements() != expectedTotal) {
                throw badGateway("The run service returned inconsistent report data totals.");
            }
            items.addAll(response.items());
            if (items.size() > expectedTotal) {
                throw badGateway("The run service returned more report data than expected.");
            }
            if (response.last()) {
                break;
            }
            if (response.items().isEmpty() || page + 1 >= response.totalPages()) {
                throw badGateway("The run service returned an incomplete report data page.");
            }
            page++;
        }
        if (items.size() != expectedTotal) {
            throw badGateway("The run service returned incomplete report data.");
        }
        return List.copyOf(items);
    }

    private <T> PageResponse<T> requirePage(PageResponse<T> response, String dataName) {
        if (response == null) {
            throw badGateway("The run service returned an empty " + dataName + " response.");
        }
        return response;
    }

    private ResponseStatusException upstreamFailure(RestClientResponseException exception) {
        if (exception.getStatusCode().is4xxClientError()) {
            return new ResponseStatusException(
                    exception.getStatusCode(),
                    "The run service rejected the report request.",
                    exception);
        }
        return badGateway("The run service could not provide report data.", exception);
    }

    private ResponseStatusException unavailable(Exception cause) {
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The run service is unavailable. Try again shortly.",
                cause);
    }

    private ResponseStatusException badGateway(String message, Exception cause) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message, cause);
    }

    private ResponseStatusException badGateway(String message) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
    }
}
