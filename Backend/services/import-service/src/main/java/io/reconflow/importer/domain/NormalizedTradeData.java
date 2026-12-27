package io.reconflow.importer.domain;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.Map;

public record NormalizedTradeData(
        int rowNumber,
        String tradeId,
        String instrumentId,
        String side,
        BigInteger quantity,
        BigDecimal price,
        String currency,
        LocalDate settlementDate,
        Map<String, String> sourceFields) {
}
