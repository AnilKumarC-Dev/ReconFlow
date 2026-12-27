package io.reconflow.importer.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import io.reconflow.contracts.FeedType;

class CsvTradeValidatorTest {

    private final CsvTradeValidator validator = new CsvTradeValidator();

    @Test
    void normalizesAnInternalFeedAndKeepsOriginalValues() {
        String csv = "\uFEFFtrade_id,instrument_id,side,quantity,price,currency,settlement_date\n"
                + " T1001 , ABC , buy , 10 , 500.0000000000 , inr , 2027-01-05\n";

        CsvValidationResult result = validate(FeedType.INTERNAL, "internal.csv", csv);

        assertTrue(result.valid());
        assertEquals(1, result.recordCount());
        assertEquals(1, result.normalizedTrades().size());
        assertEquals("T1001", result.normalizedTrades().getFirst().tradeId());
        assertEquals("BUY", result.normalizedTrades().getFirst().side());
        assertEquals("INR", result.normalizedTrades().getFirst().currency());
        assertEquals(new BigDecimal("500.0000000000"), result.normalizedTrades().getFirst().price());
        assertEquals(" buy ", result.normalizedTrades().getFirst().sourceFields().get("side"));
    }

    @Test
    void mapsExternalHeadersAndCountsQuotedMultilineRowsBySourceLine() {
        String csv = "reference,symbol,action,units,unit_price,ccy,settle_date\n"
                + "T1001,\"ABC\nCLASS\",buy,10,500,INR,2027-01-05\n"
                + "T1002,XYZ,SELL,5,100,INR,2027-01-05\n";

        CsvValidationResult result = validate(FeedType.EXTERNAL, "external.csv", csv);

        assertTrue(result.valid());
        assertEquals(2, result.recordCount());
        assertEquals(2, result.normalizedTrades().getFirst().rowNumber());
        assertEquals(4, result.normalizedTrades().get(1).rowNumber());
        assertEquals("ABC\nCLASS", result.normalizedTrades().getFirst().instrumentId());
    }

    @Test
    void reportsInvalidValuesAndBothRowsOfDuplicateReferences() {
        String csv = "trade_id,instrument_id,side,quantity,price,currency,settlement_date\n"
                + "T1,ABC,HELLO,-5,abc,ZZZ,2027-02-29\n"
                + "T1,XYZ,BUY,1,1.123456789,INR,2027-01-05\n";

        CsvValidationResult result = validate(FeedType.INTERNAL, "internal.csv", csv);
        Set<String> fields = result.issues().stream()
                .map(issue -> issue.field())
                .collect(Collectors.toSet());

        assertFalse(result.valid());
        assertEquals(2, result.recordCount());
        assertTrue(fields.containsAll(Set.of("side", "quantity", "price", "currency", "settlement_date", "trade_id")));
        assertTrue(result.issues().stream().anyMatch(issue -> issue.rowNumber() == 2 && issue.field().equals("trade_id")));
        assertTrue(result.issues().stream().anyMatch(issue -> issue.rowNumber() == 3 && issue.field().equals("trade_id")));
        assertTrue(result.normalizedTrades().isEmpty());
    }

    @Test
    void reportsMissingRequiredHeaders() {
        String csv = "trade_id,instrument_id,side,quantity,currency,settlement_date\n"
                + "T1,ABC,BUY,1,INR,2027-01-05\n";

        CsvValidationResult result = validate(FeedType.INTERNAL, "internal.csv", csv);

        assertFalse(result.valid());
        assertTrue(result.issues().stream()
                .anyMatch(issue -> issue.rowNumber() == 1 && issue.field().equals("price")));
        assertTrue(result.normalizedTrades().isEmpty());
    }

    @Test
    void rejectsMalformedCsvAndNonCsvFilesWithReadableIssues() {
        CsvValidationResult malformed = validate(
                FeedType.INTERNAL,
                "internal.csv",
                "trade_id,instrument_id,side,quantity,price,currency,settlement_date\nT1,\"unfinished");
        CsvValidationResult wrongType = validate(FeedType.INTERNAL, "internal.txt", "some text");

        assertFalse(malformed.valid());
        assertTrue(malformed.issues().stream().anyMatch(issue -> issue.field().equals("CSV")));
        assertFalse(wrongType.valid());
        assertEquals("file", wrongType.issues().getFirst().field());
    }

    @Test
    void capsReturnedIssuesAndReportsTheTotal() {
        StringBuilder csv = new StringBuilder(
                "trade_id,instrument_id,side,quantity,price,currency,settlement_date\n");
        for (int row = 1; row <= 1_001; row++) {
            csv.append("T").append(row).append(",ABC,UNKNOWN,1,500,INR,2027-01-05\n");
        }

        CsvValidationResult result = validate(FeedType.INTERNAL, "internal.csv", csv.toString());

        assertFalse(result.valid());
        assertEquals(1_001, result.issueCount());
        assertEquals(1_000, result.issues().size());
        assertTrue(result.issuesTruncated());
    }

    private CsvValidationResult validate(FeedType feedType, String fileName, String csv) {
        return validator.validate(feedType, fileName, csv.getBytes(StandardCharsets.UTF_8));
    }
}
