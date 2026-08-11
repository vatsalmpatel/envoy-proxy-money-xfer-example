package com.vppersonal.bank.bank.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vppersonal.bank.bank.dto.AccountResponse;
import com.vppersonal.bank.bank.dto.TransactionResponse;
import com.vppersonal.bank.bank.dto.TransferRequest;
import com.vppersonal.bank.bank.dto.TransferResponse;
import com.vppersonal.bank.bank.service.BankService;

@RestController
@RequestMapping("/api")
public class BankController {
    private final BankService service;

    public BankController(BankService service){
        this.service = service;
    }

    @GetMapping("/accounts")
    public List<AccountResponse> accounts() {
        return service.listAccounts().stream().map(AccountResponse::from).toList();
    }

    @GetMapping("/accounts/{id}")
    public AccountResponse account(@PathVariable String id) {
        return AccountResponse.from(service.getAccount(id));
    }

    @GetMapping("/accounts/{id}/transactions")
    public List<TransactionResponse> transactions(@PathVariable String id) {
        return service.getTransactions(id).stream().map(TransactionResponse::from).toList();
    }

    @PostMapping("/transfers")
    public TransferResponse transfer(@RequestBody TransferRequest req) {
        return TransferResponse.of(service.transfer(req.fromAccountId(), req.toAccountId(), req.amount()));
    }
}
