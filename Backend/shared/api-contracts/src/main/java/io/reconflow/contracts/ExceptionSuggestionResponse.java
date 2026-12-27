package io.reconflow.contracts;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ExceptionSuggestionResponse(
        UUID exceptionId,
        String source,
        Instant generatedAt,
        List<ExceptionSuggestion> suggestions) {
}
