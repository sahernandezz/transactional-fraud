package com.payflow.fraud.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payflow.common.entity.FraudAlert;
import com.payflow.common.event.RiskLevel;
import com.payflow.common.event.TransactionEvent;
import com.payflow.common.repository.FraudAlertRepository;
import com.payflow.fraud.dto.FraudResult;
import com.payflow.fraud.service.FraudScoringService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FraudConsumer - procesamiento de eventos de transaccion")
class FraudConsumerTest {

    @Mock private FraudScoringService scoringService;
    @Mock private KafkaTemplate<String, Object> kafkaTemplate;
    @Mock private FraudAlertRepository fraudAlertRepository;

    private FraudConsumer consumer;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();
        consumer = new FraudConsumer(scoringService, kafkaTemplate, fraudAlertRepository, objectMapper);
    }

    private TransactionEvent buildEvent() {
        return new TransactionEvent(
                "tx-abc-123", "user-001",
                new BigDecimal("200.00"), "USD",
                "Amazon", "retail", "US",
                40.71, -74.00, "4532",
                LocalDateTime.now()
        );
    }

    @Test
    @DisplayName("Riesgo LOW: no persiste alerta ni publica en Kafka")
    void lowRisk_noAlertPersisted_noKafkaMessage() {
        when(scoringService.evaluate(any())).thenReturn(
                new FraudResult(0, RiskLevel.LOW, List.of()));
        consumer.consume(buildEvent());
        verifyNoInteractions(fraudAlertRepository, kafkaTemplate);
    }

    @Test
    @DisplayName("Riesgo MEDIUM: persiste FraudAlert con datos correctos")
    void mediumRisk_alertPersistedToDatabase() {
        when(scoringService.evaluate(any())).thenReturn(
                new FraudResult(30, RiskLevel.MEDIUM, List.of("HIGH_AMOUNT: 1500")));
        consumer.consume(buildEvent());

        ArgumentCaptor<FraudAlert> captor = ArgumentCaptor.forClass(FraudAlert.class);
        verify(fraudAlertRepository).save(captor.capture());

        FraudAlert saved = captor.getValue();
        assertThat(saved.getTransactionId()).isEqualTo("tx-abc-123");
        assertThat(saved.getUserId()).isEqualTo("user-001");
        assertThat(saved.getRiskLevel()).isEqualTo(RiskLevel.MEDIUM);
        assertThat(saved.getRiskScore()).isEqualTo(30);
    }

    @Test
    @DisplayName("Riesgo HIGH: publica en topic fraud-alerts con clave de transaccion")
    void highRisk_alertPublishedToKafka() {
        when(scoringService.evaluate(any())).thenReturn(
                new FraudResult(55, RiskLevel.HIGH, List.of("GEO_ANOMALY")));
        consumer.consume(buildEvent());
        verify(kafkaTemplate).send(eq("fraud-alerts"), eq("tx-abc-123"), any());
    }

    @Test
    @DisplayName("Riesgo CRITICAL: persiste en BD y publica en Kafka")
    void criticalRisk_persistsAndPublishes() {
        when(scoringService.evaluate(any())).thenReturn(
                new FraudResult(75, RiskLevel.CRITICAL, List.of("VELOCITY", "GEO_ANOMALY")));
        consumer.consume(buildEvent());
        verify(fraudAlertRepository).save(any(FraudAlert.class));
        verify(kafkaTemplate).send(eq("fraud-alerts"), eq("tx-abc-123"), any());
    }

    @Test
    @DisplayName("El scoring service siempre es invocado independientemente del resultado")
    void scoringService_alwaysCalled() {
        when(scoringService.evaluate(any())).thenReturn(
                new FraudResult(0, RiskLevel.LOW, List.of()));
        TransactionEvent event = buildEvent();
        consumer.consume(event);
        verify(scoringService).evaluate(event);
    }
}
