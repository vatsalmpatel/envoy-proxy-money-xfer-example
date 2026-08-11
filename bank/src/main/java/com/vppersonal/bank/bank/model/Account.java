package com.vppersonal.bank.bank.model;

import java.math.BigDecimal;

public record Account(
    String id,
    String ownerName,
    Type type,
    BigDecimal balance,
    String currency
) {
    public enum Type {
        CHECKING,
        SAVINGS
    }

    public Account withBalance(BigDecimal newBalance){
        return new Account(id,ownerName, type, newBalance, currency);
    }
}
