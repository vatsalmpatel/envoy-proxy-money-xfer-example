package com.vppersonal.bank.bank.dto;

import java.math.BigDecimal;

import com.vppersonal.bank.bank.model.Account;

public record AccountResponse(
    String id,
    String ownerName,
    String type,
    BigDecimal balance,
    String currency
) {
    public static AccountResponse from(Account a){
        return new AccountResponse(a.id(), a.ownerName(), a.type().name(), a.balance(), a.currency());
    }
}
