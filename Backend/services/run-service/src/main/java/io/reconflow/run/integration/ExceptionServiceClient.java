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

import io.reconflow.contracts.ExceptionHistoryResponse;
import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.ExceptionReviewRequest;
import io.reconflow.contracts.ExceptionStatus;
import io.reconflow.contracts.ExceptionSyncResponse;
import io.reconflow.contracts.PageResponse;

import org.springframework.web.client.RestClient.Builder;;
@Component
public class ExceptionServiceClient {

    private final RestClient restClient;
    private Builder builder = RestClient.builder();

    public ExceptionServiceClient(ExceptionServiceClientProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    public ExceptionSyncResponse sync(UUID runId) {
        try {
            ExceptionSyncResponse response = restClient.post()
                    .uri("/internal/runs/{runId}/exceptions/sync", runId)
                    .retrieve()
                    .body(ExceptionSyncResponse.class);
            if (response == null || response.exceptionCount() < 0) {
                throw badGateway("The exception service returned an invalid synchronization response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The exception service returned an unreadable synchronization response.", exception);
        }
    }

    public PageResponse<ExceptionResponse> getRunExceptions(
            UUID runId,
            ExceptionStatus status,
            int page,
            int size) {
        try {
            PageResponse<ExceptionResponse> response = restClient.get()
                    .uri(uriBuilder -> {
                        var builder = uriBuilder.path("/internal/runs/{runId}/exceptions")
                                .queryParam("page", page)
                                .queryParam("size", size);
                        if (status != null) {
                            builder.queryParam("status", status);
                        }
                        return builder.build(runId);
                    })
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (response == null) {
                throw badGateway("The exception service returned an empty exceptions response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The exception service returned an unreadable exceptions response.", exception);
        }
    }

    public ExceptionResponse getException(UUID exceptionId) {
        try {
            ExceptionResponse response = restClient.get()
                    .uri("/internal/exceptions/{exceptionId}", exceptionId)
                    .retrieve()
                    .body(ExceptionResponse.class);
            if (response == null) {
                throw badGateway("The exception service returned an empty exception response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The exception service returned an unreadable exception response.", exception);
        }
    }

    public ExceptionResponse updateException(UUID exceptionId, ExceptionReviewRequest request) {
        try {
            ExceptionResponse response = restClient.patch()
                    .uri("/internal/exceptions/{exceptionId}", exceptionId)
                    .body(request)
                    .retrieve()
                    .body(ExceptionResponse.class);
            if (response == null) {
                throw badGateway("The exception service returned an empty update response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The exception service returned an unreadable update response.", exception);
        }
    }

    public PageResponse<ExceptionHistoryResponse> getHistory(UUID exceptionId, int page, int size) {
        try {
            PageResponse<ExceptionHistoryResponse> response = restClient.get()
                    .uri("/internal/exceptions/{exceptionId}/history?page={page}&size={size}", exceptionId, page, size)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (response == null) {
                throw badGateway("The exception service returned an empty history response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw unavailable(exception);
        } catch (RestClientException exception) {
            throw badGateway("The exception service returned an unreadable history response.", exception);
        }
    }

    private ResponseStatusException upstreamFailure(RestClientResponseException exception) {
        if (exception.getStatusCode().is4xxClientError()) {
            return new ResponseStatusException(
                    exception.getStatusCode(),
                    "The exception service rejected the request.",
                    exception);
        }
        return badGateway("The exception service could not complete the request.", exception);
    }

    private ResponseStatusException unavailable(Exception cause) {
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The exception service is unavailable. Try again shortly.",
                cause);
    }

    private ResponseStatusException badGateway(String message, Exception cause) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message, cause);
    }

    private ResponseStatusException badGateway(String message) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
    }
}
