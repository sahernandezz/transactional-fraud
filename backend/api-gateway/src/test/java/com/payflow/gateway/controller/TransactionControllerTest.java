package com.payflow.gateway.controller;

import com.payflow.common.entity.Transaction;
import com.payflow.common.entity.TransactionStatus;
import com.payflow.common.repository.TransactionRepository;
import com.payflow.gateway.dto.TransactionRequest;
import com.payflow.gateway.dto.TransactionResponse;
import com.payflow.gateway.service.TransactionProducerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TransactionController - endpoints REST")
class TransactionControllerTest {

    @Mock private TransactionProducerService producerService;
    @Mock private TransactionRepository transactionRepository;
    @InjectMocks private TransactionController controller;

    private TransactionRequest buildRequest() {
        return new TransactionRequest(
                "user-001", new BigDecimal("150.00"), "USD",
                "Amazon", "retail", "US", 40.71, -74.00, "4532"
        );
    }

    private Transaction buildTransaction(String id) {
        Transaction tx = new Transaction();
        tx.setId(id);
        tx.setUserId("user-001");
        tx.setAmount(new BigDecimal("150.00"));
        tx.setCurrency("USD");
        tx.setMerchantName("Amazon");
        tx.setCountry("US");
        tx.setStatus(TransactionStatus.PENDING);
        tx.setCreatedAt(LocalDateTime.now());
        return tx;
    }

    @Test
    @DisplayName("POST /api/transactions: devuelve 202 Accepted con transactionId")
    void createTransaction_returns202() {
        doNothing().when(producerService).send(any());

        ResponseEntity<Map<String, String>> response = controller.createTransaction(buildRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).containsKey("transactionId");
        assertThat(response.getBody().get("status")).isEqualTo("ACCEPTED");
    }

    @Test
    @DisplayName("POST /api/transactions: llama al producer service exactamente una vez")
    void createTransaction_callsProducerOnce() {
        doNothing().when(producerService).send(any());

        controller.createTransaction(buildRequest());

        verify(producerService, times(1)).send(any());
    }

    @Test
    @DisplayName("GET /api/transactions: devuelve lista con las transacciones recientes")
    void getTransactions_returnsList() {
        when(transactionRepository.findTop50ByOrderByCreatedAtDesc())
                .thenReturn(List.of(buildTransaction("tx-1"), buildTransaction("tx-2")));

        ResponseEntity<List<TransactionResponse>> response = controller.getRecentTransactions();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(2);
        assertThat(response.getBody().get(0).transactionId()).isEqualTo("tx-1");
    }

    @Test
    @DisplayName("GET /api/transactions: devuelve lista vacia cuando no hay transacciones")
    void getTransactions_returnsEmptyList() {
        when(transactionRepository.findTop50ByOrderByCreatedAtDesc()).thenReturn(List.of());

        ResponseEntity<List<TransactionResponse>> response = controller.getRecentTransactions();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEmpty();
    }

    @Test
    @DisplayName("GET /api/transactions/{id}: devuelve 200 con la transaccion encontrada")
    void getTransactionById_returnsTransaction() {
        when(transactionRepository.findById("tx-123"))
                .thenReturn(Optional.of(buildTransaction("tx-123")));

        ResponseEntity<TransactionResponse> response = controller.getTransaction("tx-123");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().transactionId()).isEqualTo("tx-123");
        assertThat(response.getBody().userId()).isEqualTo("user-001");
    }

    @Test
    @DisplayName("GET /api/transactions/{id}: devuelve 404 cuando no existe")
    void getTransactionById_notFound_returns404() {
        when(transactionRepository.findById("unknown-id")).thenReturn(Optional.empty());

        ResponseEntity<TransactionResponse> response = controller.getTransaction("unknown-id");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
