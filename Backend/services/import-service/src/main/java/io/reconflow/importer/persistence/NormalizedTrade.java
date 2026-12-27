package io.reconflow.importer.persistence;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import io.reconflow.contracts.NormalizedTradeResponse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "normalized_trade")
public class NormalizedTrade {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "trade_record_id", nullable = false)
    private UUID id;

    @Column(name = "file_id", nullable = false)
    private UUID fileId;

    @Column(name = "row_number", nullable = false)
    private int rowNumber;

    @Column(name = "trade_id", nullable = false, columnDefinition = "text")
    private String tradeId;

    @Column(name = "instrument_id", nullable = false, columnDefinition = "text")
    private String instrumentId;

    @Column(nullable = false, length = 4)
    private String side;

    @Column(nullable = false, columnDefinition = "numeric")
    private BigInteger quantity;

    @Column(nullable = false, columnDefinition = "numeric")
    private BigDecimal price;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "settlement_date", nullable = false)
    private LocalDate settlementDate;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "source_fields", nullable = false, columnDefinition = "jsonb")
    private Map<String, String> sourceFields;

    protected NormalizedTrade() {
    }

    public NormalizedTrade(
            UUID fileId,
            int rowNumber,
            String tradeId,
            String instrumentId,
            String side,
            BigInteger quantity,
            BigDecimal price,
            String currency,
            LocalDate settlementDate,
            Map<String, String> sourceFields) {
        this.fileId = fileId;
        this.rowNumber = rowNumber;
        this.tradeId = tradeId;
        this.instrumentId = instrumentId;
        this.side = side;
        this.quantity = quantity;
        this.price = price;
        this.currency = currency;
        this.settlementDate = settlementDate;
        this.sourceFields = sourceFields;
    }

    public NormalizedTradeResponse toResponse() {
        return new NormalizedTradeResponse(
                fileId,
                rowNumber,
                tradeId,
                instrumentId,
                side,
                quantity,
                price,
                currency,
                settlementDate,
                sourceFields);
    }
}
