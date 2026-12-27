package io.reconflow.matching.integration;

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

import io.reconflow.contracts.NormalizedTradeResponse;
import io.reconflow.contracts.PageResponse;

@Component
public class ImportServiceClient {

    private static final int PAGE_SIZE = 1_000;

    private final RestClient restClient;
    private RestClient.Builder builder = RestClient.builder();

    public ImportServiceClient(ImportClientProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    public List<NormalizedTradeResponse> getTrades(UUID fileId) {
        List<NormalizedTradeResponse> trades = new ArrayList<>();
        long expectedTotal = -1;
        int page = 0;

        while (true) {
            PageResponse<NormalizedTradeResponse> response = fetchPage(fileId, page);
            if (response.page() != page || response.items() == null) {
                throw badGateway("The import service returned an invalid trades page.");
            }
            if (expectedTotal < 0) {
                expectedTotal = response.totalElements();
            } else if (response.totalElements() != expectedTotal) {
                throw badGateway("The import service returned inconsistent trade totals.");
            }

            trades.addAll(response.items());
            if (trades.size() > expectedTotal) {
                throw badGateway("The import service returned more trades than expected.");
            }
            if (response.last()) {
                break;
            }
            if (response.items().isEmpty() || page + 1 >= response.totalPages()) {
                throw badGateway("The import service returned an incomplete trades page.");
            }
            page++;
        }

        if (trades.size() != expectedTotal) {
            throw badGateway("The import service returned an incomplete trade list.");
        }
        return List.copyOf(trades);
    }

    private PageResponse<NormalizedTradeResponse> fetchPage(UUID fileId, int page) {
        try {
            PageResponse<NormalizedTradeResponse> response = restClient.get()
                    .uri("/internal/files/{fileId}/trades?page={page}&size={size}", fileId, page, PAGE_SIZE)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (response == null) {
                throw badGateway("The import service returned an empty trades response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw badGateway("The import service could not provide normalized trades.", exception);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "The import service is unavailable. Try again shortly.",
                    exception);
        } catch (RestClientException exception) {
            throw badGateway("The import service returned an unreadable trades response.", exception);
        }
    }

    private ResponseStatusException badGateway(String message) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
    }

    private ResponseStatusException badGateway(String message, Exception cause) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message, cause);
    }
}
