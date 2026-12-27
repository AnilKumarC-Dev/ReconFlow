package io.reconflow.run.integration;

import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;

import io.reconflow.contracts.FeedType;
import io.reconflow.contracts.ImportFileResponse;

import org.springframework.web.client.RestClient.Builder;

@Component
public class ImportServiceClient {

    private final RestClient restClient;
    private Builder builder = RestClient.builder();

    public ImportServiceClient(ImportServiceClientProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    public ImportFileResponse upload(UUID runId, FeedType feedType, MultipartFile file) {
        MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("file", file.getResource())
                .filename(file.getOriginalFilename())
                .contentType(MediaType.APPLICATION_OCTET_STREAM);

        try {
            ImportFileResponse response = restClient.post()
                    .uri("/internal/runs/{runId}/files?feedType={feedType}", runId, feedType)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body.build())
                    .retrieve()
                    .body(ImportFileResponse.class);
            if (response == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "The import service returned an empty upload response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "The import service is unavailable. Try again shortly.",
                    exception);
        }
    }

    public List<ImportFileResponse> getCurrentFiles(UUID runId) {
        try {
            List<ImportFileResponse> response = restClient.get()
                    .uri("/internal/runs/{runId}/files", runId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (response == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "The import service returned an empty feed status response.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw upstreamFailure(exception);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "The import service is unavailable. Try again shortly.",
                    exception);
        }
    }

    private ResponseStatusException upstreamFailure(RestClientResponseException exception) {
        if (exception.getStatusCode().is4xxClientError()) {
            return new ResponseStatusException(
                    exception.getStatusCode(),
                    "The import service rejected the request.",
                    exception);
        }
        return new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "The import service could not complete the request.",
                exception);
    }
}
