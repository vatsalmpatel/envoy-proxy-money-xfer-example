package com.vppersonal.bank.bank.dto;

import java.util.List;

import com.vppersonal.bank.bank.model.Transaction;

public record TransferResponse(
        String status,
        List<TransactionResponse> transactions
) {
    public static TransferResponse of(List<Transaction> txns) {
        return new TransferResponse(
                "COMPLETED",
                txns.stream().map(TransactionResponse::from).toList()
        );
    }
}
