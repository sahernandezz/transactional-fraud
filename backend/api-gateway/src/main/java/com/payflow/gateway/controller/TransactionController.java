package com.payflow.gateway.controller;

import com.payflow.common.entity.Transaction;
import com.payflow.common.event.TransactionEvent;
import com.payflow.common.repository.TransactionRepository;
import com.payflow.gateway.dto.TransactionRequest;
import com.payflow.gateway.dto.TransactionResponse;
import com.payflow.gateway.service.TransactionProducerService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionProducerService producerService;
    private final TransactionRepository transactionRepository;

    public TransactionController(TransactionProducerService producerService,
                                 TransactionRepository transactionRepository) {
        this.producerService = producerService;
        this.transactionRepository = transactionRepository;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> createTransaction(@RequestBody TransactionRequest request) {
        String txId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        TransactionEvent event = new TransactionEvent(
                txId,
                request.userId(),
                request.amount(),
                request.currency() != null ? request.currency() : "USD",
                request.merchantName(),
                request.merchantCategory(),
                request.country(),
                request.latitude(),
                request.longitude(),
                request.cardLast4(),
                now
        );

        producerService.send(event);

        return ResponseEntity
                .status(HttpStatus.ACCEPTED)
                .body(Map.of(
                        "transactionId", txId,
                        "status", "ACCEPTED",
                        "message", "Transaction submitted for processing"
                ));
    }

    @GetMapping
    public ResponseEntity<List<TransactionResponse>> getRecentTransactions() {
        List<TransactionResponse> transactions = transactionRepository
                .findTop50ByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();

        return ResponseEntity.ok(transactions);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponse> getTransaction(@PathVariable String id) {
        return transactionRepository.findById(id)
                .map(this::toResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    private TransactionResponse toResponse(Transaction tx) {
        return new TransactionResponse(
                tx.getId(),
                tx.getUserId(),
                tx.getAmount(),
                tx.getCurrency(),
                tx.getMerchantName(),
                tx.getCountry(),
                tx.getStatus().name(),
                tx.getCreatedAt()
        );
    }
}

