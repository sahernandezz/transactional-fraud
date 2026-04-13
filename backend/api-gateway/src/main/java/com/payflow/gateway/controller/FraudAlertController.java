package com.payflow.gateway.controller;

import com.payflow.common.entity.FraudAlert;
import com.payflow.common.repository.FraudAlertRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fraud-alerts")
public class FraudAlertController {

    private final FraudAlertRepository fraudAlertRepository;

    public FraudAlertController(FraudAlertRepository fraudAlertRepository) {
        this.fraudAlertRepository = fraudAlertRepository;
    }

    @GetMapping
    public ResponseEntity<List<FraudAlert>> getRecentAlerts() {
        return ResponseEntity.ok(fraudAlertRepository.findTop50ByOrderByDetectedAtDesc());
    }

    @GetMapping("/transaction/{transactionId}")
    public ResponseEntity<List<FraudAlert>> getAlertsByTransaction(@PathVariable String transactionId) {
        return ResponseEntity.ok(fraudAlertRepository.findByTransactionId(transactionId));
    }
}

