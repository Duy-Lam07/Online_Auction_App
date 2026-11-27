package com.auction.server.dao;

import com.auction.common.dto.Transaction;

import java.util.List;

public interface TransactionDAO {
    List<Transaction> getTransactionsByUser(String userId);

    List<Transaction> getAllTransactions();
}