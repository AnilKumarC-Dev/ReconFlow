package io.reconflow.contracts;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonFormat;

public record NormalizedTradeResponse(
        UUID fileId,
        int rowNumber,
        String tradeId,
        String instrumentId,
        String side,
        BigInteger quantity,
        BigDecimal price,
        String currency,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
        LocalDate settlementDate,
        Map<String, String> sourceFields) {
}
