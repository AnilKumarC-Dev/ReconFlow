package io.reconflow.reporting.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.ExceptionStatus;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.MatchStatus;
import io.reconflow.contracts.NormalizedTradeResponse;

class ReportCsvGeneratorTest {

    private final ReportCsvGenerator generator = new ReportCsvGenerator();

    @Test
    void exportsOneRowPerTradeAndIncludesLatestExceptionReviewStatus() throws Exception {
        UUID runId = UUID.randomUUID();
        UUID matchId1 = UUID.randomUUID();
        UUID matchId2 = UUID.randomUUID();
        UUID matchId3 = UUID.randomUUID();
        List<MatchResultResponse> results = List.of(
                result(runId, matchId1, "T1001", MatchStatus.MATCHED, List.of(), "ABC, CLASS"),
                result(runId, matchId2, "T1002", MatchStatus.MATCHED, List.of(), "XYZ"),
                result(runId, matchId3, "T1003", MatchStatus.EXCEPTION, List.of("QUANTITY_MISMATCH"), "PQR"));
        List<ExceptionResponse> exceptions = List.of(new ExceptionResponse(
                UUID.randomUUID(),
                runId,
                matchId3,
                "T1003",
                ExceptionStatus.RESOLVED,
                List.of("QUANTITY_MISMATCH"),
                trade("T1003", "PQR", "20"),
                trade("T1003", "PQR", "22"),
                "Confirmed with the broker.",
                Instant.now(),
                Instant.now()));

        GeneratedReport generated = generator.generate(runId, results, exceptions);
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .get();
        List<CSVRecord> rows;
        try (CSVParser parser = CSVParser.parse(
                new String(generated.content(), StandardCharsets.UTF_8),
                format)) {
            rows = parser.getRecords();
        }

        assertEquals(3, rows.size());
        assertEquals("", rows.get(0).get("review_status"));
        assertEquals("RESOLVED", rows.get(2).get("review_status"));
        assertEquals("T1003", rows.get(2).get("trade_id"));
        assertEquals("EXCEPTION", rows.get(2).get("result_status"));
        assertEquals("QUANTITY_MISMATCH", rows.get(2).get("reason_codes"));
        assertEquals(3, generated.recordCount());
        assertEquals(2, generated.matchedCount());
        assertEquals(1, generated.exceptionCount());
        assertTrue(rows.get(0).get("internal_source_fields").contains("ABC, CLASS"));
    }

    @Test
    void rejectsExceptionsThatDoNotBelongToAResultInTheRun() {
        UUID runId = UUID.randomUUID();
        MatchResultResponse result = result(
                runId,
                UUID.randomUUID(),
                "T1003",
                MatchStatus.EXCEPTION,
                List.of("QUANTITY_MISMATCH"),
                "PQR");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> generator.generate(runId, List.of(result), List.of()));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
    }

    @Test
    void marksFormulaLikeTradeTextAsPlainTextInCsvExports() throws Exception {
        UUID runId = UUID.randomUUID();
        String tradeId = "=SUM(1,1)";
        MatchResultResponse result = result(
                runId,
                UUID.randomUUID(),
                tradeId,
                MatchStatus.MATCHED,
                List.of(),
                "@HYPERLINK");

        GeneratedReport generated = generator.generate(runId, List.of(result), List.of());
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get();
        try (CSVParser parser = CSVParser.parse(
                new String(generated.content(), StandardCharsets.UTF_8),
                format)) {
            CSVRecord row = parser.getRecords().getFirst();
            assertEquals("'" + tradeId, row.get("trade_id"));
            assertEquals("'@HYPERLINK", row.get("internal_instrument_id"));
        }
    }

    private MatchResultResponse result(
            UUID runId,
            UUID id,
            String tradeId,
            MatchStatus status,
            List<String> reasonCodes,
            String instrument) {
        return new MatchResultResponse(
                id,
                runId,
                tradeId,
                status,
                reasonCodes,
                trade(tradeId, instrument, "20"),
                trade(tradeId, instrument, "20"));
    }

    private NormalizedTradeResponse trade(String tradeId, String instrument, String quantity) {
        return new NormalizedTradeResponse(
                UUID.randomUUID(),
                2,
                tradeId,
                instrument,
                "BUY",
                new BigInteger(quantity),
                new BigDecimal("500.00"),
                "INR",
                LocalDate.of(2027, 1, 5),
                Map.of("trade_id", tradeId, "instrument_id", instrument));
    }
}
