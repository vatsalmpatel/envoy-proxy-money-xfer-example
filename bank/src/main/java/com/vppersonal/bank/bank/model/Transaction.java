package com.vppersonal.bank.bank.model;

import java.math.BigDecimal;
import java.time.Instant;

public record Transaction(
    String id,
    String accountId,
    Type type,
    BigDecimal amount,
    String description,
    Instant timestamp
) {
    public enum Type{
        DEBIT,
        CREDIT
    }
}
