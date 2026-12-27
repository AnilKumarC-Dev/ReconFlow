package io.reconflow.contracts;

import java.util.UUID;

public record MatchExecutionRequest(
        UUID internalFileId,
        UUID externalFileId,
        String ruleVersion) {
}
