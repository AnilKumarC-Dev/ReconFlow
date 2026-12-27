package io.reconflow.analysis.application;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import io.reconflow.contracts.ExceptionResponse;
import io.reconflow.contracts.ExceptionSuggestion;

@Component
public class ExceptionSuggestionPolicy {

    public List<ExceptionSuggestion> suggest(ExceptionResponse exception) {
        List<ExceptionSuggestion> suggestions = new ArrayList<>();
        for (String reasonCode : exception.reasonCodes()) {
            switch (reasonCode) {
                case "QUANTITY_MISMATCH" -> suggestions.add(new ExceptionSuggestion(
                        "CHECK_PARTIAL_FILLS",
                        "Check for partial fills",
                        "Compare the executed quantity with broker confirmations and any amended or cancelled fills."));
                case "PRICE_MISMATCH" -> suggestions.add(new ExceptionSuggestion(
                        "VERIFY_EXECUTION_PRICE",
                        "Verify execution price",
                        "Compare execution confirmations and the price precision used by both source systems."));
                case "INSTRUMENT_MISMATCH" -> suggestions.add(new ExceptionSuggestion(
                        "VERIFY_INSTRUMENT_MAPPING",
                        "Verify instrument identifiers",
                        "Check the source-system identifier mapping and confirm that both records refer to the same instrument."));
                case "SIDE_MISMATCH" -> suggestions.add(new ExceptionSuggestion(
                        "VERIFY_SIDE_MAPPING",
                        "Verify buy/sell mapping",
                        "Check each system's side-code mapping against the original trade confirmations."));
                case "CURRENCY_MISMATCH" -> suggestions.add(new ExceptionSuggestion(
                        "VERIFY_CURRENCY",
                        "Verify transaction currency",
                        "Compare the source currency fields and currency mapping; do not assume an FX conversion."));
                case "SETTLEMENT_DATE_MISMATCH" -> suggestions.add(new ExceptionSuggestion(
                        "CHECK_SETTLEMENT_CALENDAR",
                        "Check settlement dates",
                        "Compare source dates and confirm whether market-holiday or settlement-calendar rules differ."));
                case "MISSING_INTERNAL_TRADE" -> suggestions.add(new ExceptionSuggestion(
                        "CHECK_INTERNAL_FEED",
                        "Check the internal feed",
                        "Confirm the trade was included in the internal export and check for an expected feed delay."));
                case "MISSING_EXTERNAL_TRADE" -> suggestions.add(new ExceptionSuggestion(
                        "CHECK_EXTERNAL_FEED",
                        "Check the external feed",
                        "Confirm the broker record is in the received file and check for an expected feed delay."));
                default -> suggestions.add(new ExceptionSuggestion(
                        "REVIEW_SOURCE_RECORDS",
                        "Review source records",
                        "Compare both original records and supporting confirmations before changing the review status."));
            }
        }
        return List.copyOf(suggestions);
    }
}
