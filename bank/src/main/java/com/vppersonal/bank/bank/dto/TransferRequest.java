package com.vppersonal.bank.bank.dto;

import java.math.BigDecimal;

public record TransferRequest(String fromAccountId, String toAccountId, BigDecimal amount) {
    
}
