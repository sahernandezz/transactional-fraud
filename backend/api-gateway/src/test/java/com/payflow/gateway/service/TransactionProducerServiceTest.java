package com.payflow.gateway.service;

import com.payflow.common.event.TransactionEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TransactionProducerService - publicacion en Kafka")
class TransactionProducerServiceTest {

    @Mock private KafkaTemplate<String, Object> kafkaTemplate;
    @InjectMocks private TransactionProducerService producerService;

    private TransactionEvent buildEvent(String userId) {
        return new TransactionEvent(
                "tx-999", userId,
                new BigDecimal("100.00"), "USD",
                "Walmart", "retail", "US",
                40.71, -74.00, "9012",
                LocalDateTime.now()
        );
    }

    @Test
    @DisplayName("Publica en el topic 'transactions'")
    void send_publishesToTransactionsTopic() {
        when(kafkaTemplate.send(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));

        producerService.send(buildEvent("user-001"));

        verify(kafkaTemplate).send(eq("transactions"), any(), any());
    }

    @Test
    @DisplayName("Usa el userId como clave de particion para garantizar afinidad por usuario")
    void send_usesUserIdAsPartitionKey() {
        when(kafkaTemplate.send(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));

        producerService.send(buildEvent("user-007"));

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("transactions"), keyCaptor.capture(), any());
        assertThat(keyCaptor.getValue()).isEqualTo("user-007");
    }

    @Test
    @DisplayName("Publica el evento completo sin modificarlo")
    void send_publishesOriginalEvent() {
        when(kafkaTemplate.send(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));

        TransactionEvent event = buildEvent("user-001");
        producerService.send(event);

        ArgumentCaptor<Object> valueCaptor = ArgumentCaptor.forClass(Object.class);
        verify(kafkaTemplate).send(any(), any(), valueCaptor.capture());
        assertThat(valueCaptor.getValue()).isEqualTo(event);
    }
}
