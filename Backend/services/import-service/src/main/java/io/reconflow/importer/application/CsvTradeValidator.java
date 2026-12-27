package io.reconflow.importer.application;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import io.reconflow.contracts.FeedType;
import io.reconflow.contracts.ValidationIssue;
import io.reconflow.importer.domain.NormalizedTradeData;

@Component
public class CsvTradeValidator {

    private static final int MAX_RETURNED_ISSUES = 1_000;
    private static final int MAX_PRICE_SCALE = 8;
    private static final Pattern POSITIVE_INTEGER = Pattern.compile("[0-9]+");
    private static final Pattern DECIMAL = Pattern.compile("(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)");
    private static final Pattern ISO_DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");
    private static final List<String> CANONICAL_FIELDS = List.of(
            "trade_id",
            "instrument_id",
            "side",
            "quantity",
            "price",
            "currency",
            "settlement_date");
    private static final Map<FeedType, List<String>> REQUIRED_HEADERS = Map.of(
            FeedType.INTERNAL,
            List.of("trade_id", "instrument_id", "side", "quantity", "price", "currency", "settlement_date"),
            FeedType.EXTERNAL,
            List.of("reference", "symbol", "action", "units", "unit_price", "ccy", "settle_date"));
    private static final Set<String> SUPPORTED_CURRENCIES = Currency.getAvailableCurrencies().stream()
            .map(Currency::getCurrencyCode)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());

    public CsvValidationResult validate(FeedType feedType, String fileName, byte[] content) {
        IssueCollector issues = new IssueCollector();
        List<NormalizedTradeData> normalizedTrades = new ArrayList<>();
        ParseState state = new ParseState();

        if (fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            issues.add(null, "file", "Choose a CSV file.");
            return result(issues, state, normalizedTrades);
        }
        if (content.length == 0) {
            issues.add(null, "file", "The file is empty.");
            return result(issues, state, normalizedTrades);
        }

        int offset = hasUtf8Bom(content) ? 3 : 0;
        var decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(content, offset, content.length - offset), decoder)) {
            parse(feedType, reader, issues, state, normalizedTrades);
        } catch (CharacterCodingException exception) {
            issues.add(null, "CSV", "The file must use UTF-8 encoding.");
        } catch (IOException exception) {
            issues.add(null, "CSV", "The CSV file could not be read.");
        } catch (UncheckedIOException exception) {
            issues.add(null, "CSV", "The CSV file is malformed.");
        } catch (IllegalStateException exception) {
            if (exception.getCause() instanceof IOException) {
                issues.add(null, "CSV", "The CSV file is malformed.");
            } else {
                throw exception;
            }
        }

        return result(issues, state, normalizedTrades);
    }

    private void parse(
            FeedType feedType,
            Reader reader,
            IssueCollector issues,
            ParseState state,
            List<NormalizedTradeData> normalizedTrades) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setIgnoreEmptyLines(false)
                .setTrim(false)
                .get();

        try (CSVParser parser = CSVParser.parse(reader, format)) {
            Iterator<CSVRecord> records = parser.iterator();
            if (!records.hasNext()) {
                issues.add(null, "file", "The file contains no header row.");
                return;
            }

            CSVRecord headerRecord = records.next();
            long previousLine = parser.getCurrentLineNumber();
            if (isEmpty(headerRecord)) {
                issues.add(1, "CSV", "The first row must contain the feed headers.");
                return;
            }

            Map<String, Integer> headerIndexes = new HashMap<>();
            for (int index = 0; index < headerRecord.size(); index++) {
                String header = headerRecord.get(index).strip();
                if (header.isEmpty()) {
                    issues.add(1, "CSV", "Header names cannot be empty.");
                } else if (headerIndexes.putIfAbsent(header, index) != null) {
                    issues.add(1, header, "Duplicate column name.");
                }
            }

            List<String> requiredHeaders = REQUIRED_HEADERS.get(feedType);
            for (String required : requiredHeaders) {
                if (!headerIndexes.containsKey(required)) {
                    issues.add(1, required, "Required column \"" + required + "\" is missing.");
                }
            }

            while (records.hasNext()) {
                CSVRecord record = records.next();
                long rowLine = previousLine + 1;
                previousLine = parser.getCurrentLineNumber();
                if (isEmpty(record)) {
                    continue;
                }
                state.recordCount++;
                int rowNumber = Math.toIntExact(rowLine);
                int issueCountBeforeRow = issues.totalCount();

                if (record.size() != headerRecord.size()) {
                    issues.add(
                            rowNumber,
                            "CSV",
                            "Expected " + headerRecord.size() + " columns but found " + record.size() + ".");
                }

                Map<String, String> rawValues = new LinkedHashMap<>();
                Map<String, String> values = new LinkedHashMap<>();
                for (int index = 0; index < requiredHeaders.size(); index++) {
                    String field = CANONICAL_FIELDS.get(index);
                    Integer headerIndex = headerIndexes.get(requiredHeaders.get(index));
                    String rawValue = headerIndex != null && headerIndex < record.size()
                            ? record.get(headerIndex)
                            : "";
                    rawValues.put(field, rawValue);
                    values.put(field, rawValue.strip());
                }

                validateRow(rowNumber, values, issues);
                String tradeId = values.get("trade_id");
                if (!tradeId.isEmpty()) {
                    Integer firstRow = state.firstSeenTradeIds.putIfAbsent(tradeId, rowNumber);
                    if (firstRow != null) {
                        issues.add(firstRow, "trade_id", "Duplicate trade reference also appears on row " + rowNumber + ".");
                        issues.add(rowNumber, "trade_id", "Duplicate trade reference first appeared on row " + firstRow + ".");
                    }
                }

                if (issues.totalCount() == issueCountBeforeRow) {
                    normalizedTrades.add(normalize(rowNumber, values, rawValues));
                }
            }
        }
    }

    private void validateRow(int rowNumber, Map<String, String> values, IssueCollector issues) {
        for (String field : CANONICAL_FIELDS) {
            if (values.get(field).isEmpty()) {
                issues.add(rowNumber, field, "Value is required.");
            }
        }

        String side = values.get("side").toUpperCase(Locale.ROOT);
        if (!side.isEmpty() && !side.equals("BUY") && !side.equals("SELL")) {
            issues.add(rowNumber, "side", "Side must be BUY or SELL.");
        }

        String quantity = values.get("quantity");
        if (!quantity.isEmpty()
                && (!POSITIVE_INTEGER.matcher(quantity).matches() || new BigInteger(quantity).signum() <= 0)) {
            issues.add(rowNumber, "quantity", "Quantity must be a positive whole number.");
        }

        String price = values.get("price");
        if (!price.isEmpty()) {
            if (!DECIMAL.matcher(price).matches()) {
                issues.add(rowNumber, "price", "Price must be a positive decimal number.");
            } else {
                BigDecimal decimal = new BigDecimal(price);
                if (decimal.signum() <= 0) {
                    issues.add(rowNumber, "price", "Price must be greater than zero.");
                } else if (decimal.stripTrailingZeros().scale() > MAX_PRICE_SCALE) {
                    issues.add(rowNumber, "price", "Price supports up to 8 decimal places.");
                }
            }
        }

        String currency = values.get("currency").toUpperCase(Locale.ROOT);
        if (!currency.isEmpty()) {
            if (!currency.matches("[A-Z]{3}") || !SUPPORTED_CURRENCIES.contains(currency)) {
                issues.add(rowNumber, "currency", "Currency must be a supported ISO 4217 code.");
            }
        }

        String date = values.get("settlement_date");
        if (!date.isEmpty()) {
            if (!ISO_DATE.matcher(date).matches()) {
                issues.add(rowNumber, "settlement_date", "Date must use the YYYY-MM-DD format.");
            } else {
                try {
                    LocalDate.parse(date, DateTimeFormatter.ISO_LOCAL_DATE);
                } catch (DateTimeParseException exception) {
                    issues.add(rowNumber, "settlement_date", "Date must be a valid calendar date.");
                }
            }
        }
    }

    private NormalizedTradeData normalize(
            int rowNumber,
            Map<String, String> values,
            Map<String, String> rawValues) {
        return new NormalizedTradeData(
                rowNumber,
                values.get("trade_id"),
                values.get("instrument_id"),
                values.get("side").toUpperCase(Locale.ROOT),
                new BigInteger(values.get("quantity")),
                new BigDecimal(values.get("price")),
                values.get("currency").toUpperCase(Locale.ROOT),
                LocalDate.parse(values.get("settlement_date"), DateTimeFormatter.ISO_LOCAL_DATE),
                Map.copyOf(rawValues));
    }

    private CsvValidationResult result(
            IssueCollector issues,
            ParseState state,
            List<NormalizedTradeData> normalizedTrades) {
        boolean valid = issues.totalCount() == 0;
        return new CsvValidationResult(
                valid,
                state.recordCount,
                issues.totalCount(),
                issues.totalCount() > issues.values().size(),
                List.copyOf(issues.values()),
                valid ? List.copyOf(normalizedTrades) : List.of());
    }

    private boolean hasUtf8Bom(byte[] content) {
        return content.length >= 3
                && (content[0] & 0xFF) == 0xEF
                && (content[1] & 0xFF) == 0xBB
                && (content[2] & 0xFF) == 0xBF;
    }

    private boolean isEmpty(CSVRecord record) {
        for (String value : record) {
            if (!value.isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static final class ParseState {
        private int recordCount;
        private final Map<String, Integer> firstSeenTradeIds = new HashMap<>();
    }

    private static final class IssueCollector {
        private final List<ValidationIssue> issues = new ArrayList<>();
        private int totalCount;

        private void add(Integer rowNumber, String field, String message) {
            totalCount++;
            if (issues.size() < MAX_RETURNED_ISSUES) {
                issues.add(new ValidationIssue(rowNumber, field, message));
            }
        }

        private int totalCount() {
            return totalCount;
        }

        private List<ValidationIssue> values() {
            return issues;
        }
    }
}
