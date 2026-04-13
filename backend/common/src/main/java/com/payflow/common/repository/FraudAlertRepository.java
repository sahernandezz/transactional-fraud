package com.payflow.common.repository;

import com.payflow.common.entity.FraudAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FraudAlertRepository extends JpaRepository<FraudAlert, String> {

    List<FraudAlert> findTop50ByOrderByDetectedAtDesc();

    List<FraudAlert> findByTransactionId(String transactionId);

    List<FraudAlert> findByRiskLevel(com.payflow.common.event.RiskLevel riskLevel);
}

