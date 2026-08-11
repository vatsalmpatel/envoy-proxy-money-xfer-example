package com.vppersonal.bank.bank.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;

import com.vppersonal.bank.bank.exception.InsufficientFundsException;
import com.vppersonal.bank.bank.model.Account;
import com.vppersonal.bank.bank.model.Transaction;
import com.vppersonal.bank.bank.repository.BankRepository;

@Service
public class BankService {
    private final BankRepository repository;

    public BankService(BankRepository repository){
        this.repository = repository;
    }

    public List<Account> listAccounts(){
        return repository.findAllAccounts();
    }

    public Account getAccount(String id){
        return repository.findAccount(id);
    }

    public List<Transaction> getTransactions(String accountId){
        repository.findAccount(accountId);
        return repository.findTransactionsForAccount(accountId);
    }

    public synchronized List<Transaction> transfer(String fromId, String toId, BigDecimal amount){
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0){
            throw new IllegalArgumentException("amount must be positive");
        }

        Account from = repository.findAccount(fromId);
        Account to = repository.findAccount(toId);

        if (from.balance().compareTo(amount) < 0){
            throw new InsufficientFundsException(fromId);
        }

        repository.save(from.withBalance(from.balance().subtract(amount)));
        repository.save(to.withBalance(to.balance().add(amount)));

        Transaction debit = new Transaction(repository.nextTransactionId(), fromId, Transaction.Type.DEBIT, amount, "Transfer to " + toId, Instant.now());
        Transaction credit = new Transaction(repository.nextTransactionId(), toId, Transaction.Type.CREDIT, amount, "Transfer from " + fromId, Instant.now());

        repository.addTransaction(debit);
        repository.addTransaction(credit);

        return List.of(debit, credit);
    }
}
