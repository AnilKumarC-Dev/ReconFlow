package io.reconflow.importer.api;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.FeedType;
import io.reconflow.contracts.ImportFileResponse;
import io.reconflow.contracts.NormalizedTradeResponse;
import io.reconflow.contracts.PageResponse;
import io.reconflow.importer.application.ImportWorkflowService;

@RestController
@RequestMapping("/internal")
public class ImportInternalController {

    private final ImportWorkflowService importWorkflowService;

    public ImportInternalController(ImportWorkflowService importWorkflowService) {
        this.importWorkflowService = importWorkflowService;
    }

    @PostMapping(
            path = "/runs/{runId}/files",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportFileResponse> upload(
            @PathVariable UUID runId,
            @RequestParam("feedType") FeedType feedType,
            @RequestPart("file") MultipartFile file) {
        try {
            ImportFileResponse uploaded = importWorkflowService.upload(
                    runId,
                    feedType,
                    file.getOriginalFilename(),
                    file.getBytes());
            return ResponseEntity.status(HttpStatus.CREATED).body(uploaded);
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "The uploaded file could not be read.",
                    exception);
        }
    }

    @GetMapping("/runs/{runId}/files")
    public List<ImportFileResponse> currentFiles(@PathVariable UUID runId) {
        return importWorkflowService.getCurrentFiles(runId);
    }

    @GetMapping("/files/{fileId}/trades")
    public PageResponse<NormalizedTradeResponse> normalizedTrades(
            @PathVariable UUID fileId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "500") int size) {
        return importWorkflowService.getNormalizedTrades(fileId, page, size);
    }
}
