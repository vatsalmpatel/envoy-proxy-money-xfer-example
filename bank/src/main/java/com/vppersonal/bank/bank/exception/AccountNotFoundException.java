package com.vppersonal.bank.bank.exception;

public class AccountNotFoundException extends RuntimeException{
    public AccountNotFoundException(String accountId){
        super("No account with id " + accountId);
    }
}
