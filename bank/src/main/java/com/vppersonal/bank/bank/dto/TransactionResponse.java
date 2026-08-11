package com.vppersonal.bank.bank.dto;


import java.math.BigDecimal;
import java.time.Instant;

import com.vppersonal.bank.bank.model.Transaction;

public record TransactionResponse(
        String id,
        String accountId,
        String type,
        BigDecimal amount,
        String description,
        Instant timestamp
) {
    public static TransactionResponse from(Transaction t) {
        return new TransactionResponse(t.id(), t.accountId(), t.type().name(),
                t.amount(), t.description(), t.timestamp());
    }
}
