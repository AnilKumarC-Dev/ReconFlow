package io.reconflow.reporting.application;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.MatchResultResponse;
import io.reconflow.contracts.MatchStatus;
import io.reconflow.contracts.NormalizedTradeResponse;

@Component
public class ReportCsvGenerator {

    private static final String[] HEADERS = {
        "run_id",
        "result_id",
        "exception_id",
        "trade_id",
        "result_status",
        "review_status",
        "reason_codes",
        "internal_file_id",
        "internal_row_number",
        "internal_instrument_id",
        "internal_side",
        "internal_quantity",
        "internal_price",
        "internal_currency",
        "internal_settlement_date",
        "internal_source_fields",
        "external_file_id",
        "external_row_number",
        "external_instrument_id",
        "external_side",
        "external_quantity",
        "external_price",
        "external_currency",
        "external_settlement_date",
        "external_source_fields"
    };

    private final ObjectMapper objectMapper = new ObjectMapper();

    // public ReportCsvGenerator(ObjectMapper objectMapper) {
    //     this.objectMapper = objectMapper;
    // }

    public GeneratedReport generate(
            UUID runId,
            List<MatchResultResponse> results,
            List<ExceptionResponse> exceptions) {
        Map<UUID, ExceptionResponse> exceptionsByResult = new HashMap<>();
        for (ExceptionResponse exception : exceptions) {
            if (exception == null
                    || exception.id() == null
                    || exception.matchResultId() == null
                    || exception.status() == null
                    || exception.reasonCodes() == null
                    || exception.reasonCodes().isEmpty()
                    || exception.reasonCodes().stream().anyMatch(code -> code == null || code.isBlank())
                    || !runId.equals(exception.runId())
                    || exceptionsByResult.putIfAbsent(exception.matchResultId(), exception) != null) {
                throw invalidReportData("The exception service returned inconsistent report data.");
            }
        }

        long matchedCount = 0;
        long exceptionCount = 0;
        HashSet<String> tradeIds = new HashSet<>();
        try (StringWriter writer = new StringWriter();
                CSVPrinter printer = new CSVPrinter(
                        writer,
                        CSVFormat.DEFAULT.builder().setHeader(HEADERS).get())) {
            for (MatchResultResponse result : results) {
                        if (result == null
                                || result.id() == null
                                || result.status() == null
                                || result.tradeId() == null
                                || result.tradeId().isBlank()
                                || result.reasonCodes() == null
                                || result.reasonCodes().stream().anyMatch(code -> code == null || code.isBlank())
                                || !runId.equals(result.runId())
                                || !tradeIds.add(result.tradeId())) {
                    throw invalidReportData("The matching service returned duplicate or mismatched report rows.");
                }

                ExceptionResponse exception = exceptionsByResult.remove(result.id());
                if (result.status() == MatchStatus.MATCHED) {
                            if (exception != null || !result.reasonCodes().isEmpty()
                                    || result.internalTrade() == null || result.externalTrade() == null) {
                        throw invalidReportData("A matched result unexpectedly has an exception review record.");
                    }
                    matchedCount++;
                } else if (result.status() == MatchStatus.EXCEPTION) {
                            if (exception == null || result.reasonCodes().isEmpty()
                                    || !result.tradeId().equals(exception.tradeId())
                                    || !result.reasonCodes().equals(exception.reasonCodes())
                                    || (result.internalTrade() == null && result.externalTrade() == null)) {
                        throw invalidReportData("An exceptional result has no exception review record.");
                    }
                    exceptionCount++;
                } else {
                    throw invalidReportData("The matching service returned an unsupported result status.");
                }

                printer.printRecord(row(runId, result, exception));
            }
            if (!exceptionsByResult.isEmpty()) {
                throw invalidReportData("The exception service returned results not present in the run.");
            }
            printer.flush();
            return new GeneratedReport(
                    writer.toString().getBytes(StandardCharsets.UTF_8),
                    results.size(),
                    matchedCount,
                    exceptionCount);
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "The CSV report could not be generated.",
                    exception);
        }
    }

    private List<String> row(
            UUID runId,
            MatchResultResponse result,
            ExceptionResponse exception) throws JsonProcessingException {
        List<String> row = new ArrayList<>(HEADERS.length);
        row.add(runId.toString());
        row.add(result.id().toString());
        row.add(exception == null ? "" : exception.id().toString());
        row.add(spreadsheetSafeText(result.tradeId()));
        row.add(result.status().name());
        row.add(exception == null ? "" : exception.status().name());
        row.add(String.join("|", result.reasonCodes()));
        appendTrade(row, result.internalTrade(), result.tradeId());
        appendTrade(row, result.externalTrade(), result.tradeId());
        return row;
    }

    private void appendTrade(
            List<String> row,
            NormalizedTradeResponse trade,
            String expectedTradeId) throws JsonProcessingException {
        if (trade == null) {
            row.addAll(List.of("", "", "", "", "", "", "", "", ""));
            return;
        }
        if (trade.sourceFields() == null
                || trade.sourceFields().keySet().stream().anyMatch(Objects::isNull)
                || trade.sourceFields().values().stream().anyMatch(Objects::isNull)) {
            throw invalidReportData("A source trade is missing its original field values.");
        }
        if (trade.fileId() == null
                || trade.rowNumber() < 2
                || !expectedTradeId.equals(trade.tradeId())
                || trade.instrumentId() == null
                || trade.side() == null
                || trade.quantity() == null
                || trade.price() == null
                || trade.currency() == null
                || trade.settlementDate() == null) {
            throw invalidReportData("A source trade is missing required values.");
        }
        row.add(trade.fileId().toString());
        row.add(Integer.toString(trade.rowNumber()));
        row.add(spreadsheetSafeText(trade.instrumentId()));
        row.add(spreadsheetSafeText(trade.side()));
        row.add(trade.quantity().toString());
        row.add(trade.price().toPlainString());
        row.add(spreadsheetSafeText(trade.currency()));
        row.add(trade.settlementDate().toString());
        row.add(objectMapper.writeValueAsString(new TreeMap<>(trade.sourceFields())));
    }

    private String spreadsheetSafeText(String value) {
        int index = 0;
        while (index < value.length()
                && (Character.isWhitespace(value.charAt(index)) || Character.isISOControl(value.charAt(index)))) {
            index++;
        }
        if (index < value.length() && "=+-@".indexOf(value.charAt(index)) >= 0) {
            return "'" + value;
        }
        return value;
    }

    private ResponseStatusException invalidReportData(String message) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
    }
}
