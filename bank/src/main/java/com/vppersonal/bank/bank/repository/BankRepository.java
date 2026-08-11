package com.vppersonal.bank.bank.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

import com.vppersonal.bank.bank.exception.AccountNotFoundException;
import com.vppersonal.bank.bank.model.Account;
import com.vppersonal.bank.bank.model.Transaction;

import org.springframework.stereotype.Repository;

@Repository
public class BankRepository {
    private final Map<String,Account> accounts = new ConcurrentHashMap<>();
    private final List<Transaction> transactions = new CopyOnWriteArrayList<>();
    private final AtomicLong txCounter = new AtomicLong(1000);

    public BankRepository() {
        save(new Account("acc-001", "Ada Lovelace", Account.Type.CHECKING, new BigDecimal("4200.00"), "USD"));
        save(new Account("acc-002", "Alan Turing", Account.Type.SAVINGS, new BigDecimal("15750.50"), "USD"));
        save(new Account("acc-003", "Grace Hopper", Account.Type.CHECKING, new BigDecimal("980.25"), "USD"));
    }

    public List<Account> findAllAccounts(){
        return List.copyOf(accounts.values());
    }

    public Account findAccount(String id){
        Account a = accounts.get(id);
        if (a == null){
            throw new AccountNotFoundException(id);
        }
        return a;
    }

    public void save(Account account){
        accounts.put(account.id(),account);
    }

    public List<Transaction> findTransactionsForAccount(String accountId){
        return transactions.stream().filter(t -> t.accountId().equals(accountId)).toList();
    }

    public void addTransaction(Transaction transaction){
        transactions.add(transaction);
    }

    public String nextTransactionId(){
        return "txn-" + txCounter.incrementAndGet();
    }
}
