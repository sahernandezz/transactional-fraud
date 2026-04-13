package com.payflow.common.repository;

import com.payflow.common.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, String> {

    List<Transaction> findTop50ByOrderByCreatedAtDesc();

    List<Transaction> findByUserIdOrderByCreatedAtDesc(String userId);

    long countByUserId(String userId);
}

