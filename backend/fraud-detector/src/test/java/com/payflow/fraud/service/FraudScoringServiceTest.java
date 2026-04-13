package com.payflow.fraud.service;

import com.payflow.common.event.RiskLevel;
import com.payflow.common.event.TransactionEvent;
import com.payflow.fraud.dto.FraudResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("FraudScoringService — reglas de detección de fraude")
class FraudScoringServiceTest {

    private FraudScoringService service;
    private static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 4, 13, 12, 0, 0);

    @BeforeEach
    void setUp() {
        service = new FraudScoringService();
    }

    // ── Helper ────────────────────────────────────────────────────

    private TransactionEvent buildEvent(String userId, BigDecimal amount,
                                        String category, String country,
                                        LocalDateTime timestamp) {
        return new TransactionEvent(
                "tx-" + System.nanoTime(),
                userId,
                amount,
                "USD",
                "TestMerchant",
                category,
                country,
                40.7128, -74.0060,
                "1234",
                timestamp
        );
    }

    // ── Riesgo bajo (caso normal) ─────────────────────────────────

    @Nested
    @DisplayName("Transacción normal")
    class Normal {

        @Test
        @DisplayName("Ninguna regla se activa → riesgo LOW y score 0")
        void noRulesTriggered_returnsLow() {
            TransactionEvent event = buildEvent("user-1", new BigDecimal("50.00"),
                    "retail", "US", BASE_TIME);

            FraudResult result = service.evaluate(event);

            assertThat(result.riskLevel()).isEqualTo(RiskLevel.LOW);
            assertThat(result.score()).isEqualTo(0);
            assertThat(result.triggeredRules()).isEmpty();
        }
    }

    // ── Regla 1: Velocidad ────────────────────────────────────────

    @Nested
    @DisplayName("Regla VELOCITY — más de 5 transacciones por minuto")
    class Velocity {

        @Test
        @DisplayName("Exactamente 5 transacciones → no se activa (umbral no superado)")
        void fiveTransactions_noAlert() {
            for (int i = 0; i < 4; i++) {
                service.evaluate(buildEvent("user-vel", new BigDecimal("10.00"),
                        "retail", "US", BASE_TIME.plusSeconds(i)));
            }

            FraudResult result = service.evaluate(buildEvent("user-vel", new BigDecimal("10.00"),
                    "retail", "US", BASE_TIME.plusSeconds(5)));

            assertThat(result.triggeredRules()).noneMatch(r -> r.startsWith("VELOCITY"));
        }

        @Test
        @DisplayName("6 transacciones en un minuto → regla VELOCITY activada (+35)")
        void sixTransactions_triggersVelocity() {
            for (int i = 0; i < 6; i++) {
                service.evaluate(buildEvent("user-fast", new BigDecimal("10.00"),
                        "retail", "US", BASE_TIME.plusSeconds(i)));
            }

            FraudResult result = service.evaluate(buildEvent("user-fast", new BigDecimal("10.00"),
                    "retail", "US", BASE_TIME.plusSeconds(7)));

            assertThat(result.triggeredRules()).anyMatch(r -> r.startsWith("VELOCITY"));
            assertThat(result.score()).isGreaterThanOrEqualTo(35);
        }

        @Test
        @DisplayName("Transacciones de usuarios distintos no interfieren entre sí")
        void differentUsers_independentVelocityWindows() {
            for (int i = 0; i < 6; i++) {
                service.evaluate(buildEvent("user-A", new BigDecimal("10.00"),
                        "retail", "US", BASE_TIME.plusSeconds(i)));
            }

            // user-B solo tiene 1 transacción → no debe disparar velocidad
            FraudResult result = service.evaluate(buildEvent("user-B", new BigDecimal("10.00"),
                    "retail", "US", BASE_TIME));

            assertThat(result.triggeredRules()).noneMatch(r -> r.startsWith("VELOCITY"));
        }
    }

    // ── Regla 2: Monto alto ───────────────────────────────────────

    @Nested
    @DisplayName("Regla HIGH_AMOUNT — monto mayor a $1,000")
    class HighAmount {

        @Test
        @DisplayName("Monto igual a $1,000 → no se activa (umbral exacto)")
        void exactThreshold_noAlert() {
            TransactionEvent event = buildEvent("user-2", new BigDecimal("1000.00"),
                    "retail", "US", BASE_TIME);

            FraudResult result = service.evaluate(event);

            assertThat(result.triggeredRules()).noneMatch(r -> r.startsWith("HIGH_AMOUNT"));
        }

        @Test
        @DisplayName("Monto $1,000.01 → regla HIGH_AMOUNT activada (+30)")
        void aboveThreshold_triggersHighAmount() {
            TransactionEvent event = buildEvent("user-2", new BigDecimal("1000.01"),
                    "retail", "US", BASE_TIME);

            FraudResult result = service.evaluate(event);

            assertThat(result.triggeredRules()).anyMatch(r -> r.startsWith("HIGH_AMOUNT"));
            assertThat(result.score()).isGreaterThanOrEqualTo(30);
        }

        @Test
        @DisplayName("Monto $5,000 → nivel de riesgo al menos MEDIUM")
        void highAmount_riskLevelAtLeastMedium() {
            TransactionEvent event = buildEvent("user-2", new BigDecimal("5000.00"),
                    "retail", "US", BASE_TIME);

            FraudResult result = service.evaluate(event);

            assertThat(result.riskLevel()).isNotEqualTo(RiskLevel.LOW);
        }
    }

    // ── Regla 3: Anomalía geográfica ──────────────────────────────

    @Nested
    @DisplayName("Regla GEO_ANOMALY — cambio de país en menos de 1 hora")
    class GeoAnomaly {

        @Test
        @DisplayName("Primera transacción de un usuario → sin historial, no se activa")
        void firstTransaction_noAlert() {
            TransactionEvent event = buildEvent("user-geo", new BigDecimal("100.00"),
                    "retail", "US", BASE_TIME);

            FraudResult result = service.evaluate(event);

            assertThat(result.triggeredRules()).noneMatch(r -> r.startsWith("GEO_ANOMALY"));
        }

        @Test
        @DisplayName("Cambio de país en menos de 1 hora → regla GEO_ANOMALY activada (+40)")
        void countryChangeUnderOneHour_triggersGeoAnomaly() {
            service.evaluate(buildEvent("user-geo2", new BigDecimal("100.00"),
                    "retail", "US", BASE_TIME));

            FraudResult result = service.evaluate(buildEvent("user-geo2", new BigDecimal("100.00"),
                    "retail", "JP", BASE_TIME.plusMinutes(30)));

            assertThat(result.triggeredRules()).anyMatch(r -> r.startsWith("GEO_ANOMALY"));
            assertThat(result.score()).isGreaterThanOrEqualTo(40);
        }

        @Test
        @DisplayName("Cambio de país después de más de 1 hora → no se activa")
        void countryChangeOverOneHour_noAlert() {
            service.evaluate(buildEvent("user-geo3", new BigDecimal("100.00"),
                    "retail", "US", BASE_TIME));

            FraudResult result = service.evaluate(buildEvent("user-geo3", new BigDecimal("100.00"),
                    "retail", "DE", BASE_TIME.plusHours(2)));

            assertThat(result.triggeredRules()).noneMatch(r -> r.startsWith("GEO_ANOMALY"));
        }

        @Test
        @DisplayName("Mismo país en transacciones consecutivas → no se activa")
        void sameCountry_noAlert() {
            service.evaluate(buildEvent("user-geo4", new BigDecimal("100.00"),
                    "retail", "US", BASE_TIME));

            FraudResult result = service.evaluate(buildEvent("user-geo4", new BigDecimal("100.00"),
                    "retail", "US", BASE_TIME.plusMinutes(10)));

            assertThat(result.triggeredRules()).noneMatch(r -> r.startsWith("GEO_ANOMALY"));
        }
    }

    // ── Regla 4: Categoría sospechosa ─────────────────────────────

    @Nested
    @DisplayName("Regla SUSPICIOUS_CATEGORY — categorías de alto riesgo")
    class SuspiciousCategory {

        @Test
        @DisplayName("Categoría 'gambling' → regla SUSPICIOUS_CATEGORY activada (+20)")
        void gambling_triggersRule() {
            FraudResult result = service.evaluate(buildEvent("user-3", new BigDecimal("50.00"),
                    "gambling", "US", BASE_TIME));

            assertThat(result.triggeredRules()).anyMatch(r -> r.startsWith("SUSPICIOUS_CATEGORY"));
            assertThat(result.score()).isEqualTo(20);
        }

        @Test
        @DisplayName("Categoría 'crypto' → regla SUSPICIOUS_CATEGORY activada (+20)")
        void crypto_triggersRule() {
            FraudResult result = service.evaluate(buildEvent("user-3", new BigDecimal("50.00"),
                    "crypto", "US", BASE_TIME));

            assertThat(result.triggeredRules()).anyMatch(r -> r.startsWith("SUSPICIOUS_CATEGORY"));
        }

        @Test
        @DisplayName("Categoría 'money_transfer' → regla SUSPICIOUS_CATEGORY activada (+20)")
        void moneyTransfer_triggersRule() {
            FraudResult result = service.evaluate(buildEvent("user-3", new BigDecimal("50.00"),
                    "money_transfer", "US", BASE_TIME));

            assertThat(result.triggeredRules()).anyMatch(r -> r.startsWith("SUSPICIOUS_CATEGORY"));
        }

        @Test
        @DisplayName("Categoría 'retail' → no se activa")
        void retail_noAlert() {
            FraudResult result = service.evaluate(buildEvent("user-3", new BigDecimal("50.00"),
                    "retail", "US", BASE_TIME));

            assertThat(result.triggeredRules()).noneMatch(r -> r.startsWith("SUSPICIOUS_CATEGORY"));
        }
    }

    // ── Niveles de riesgo ─────────────────────────────────────────

    @Nested
    @DisplayName("Cálculo de nivel de riesgo por puntaje acumulado")
    class RiskLevels {

        @Test
        @DisplayName("Score < 30 → LOW")
        void score_low() {
            // Sin reglas activas
            FraudResult result = service.evaluate(buildEvent("user-r", new BigDecimal("10.00"),
                    "retail", "US", BASE_TIME));
            assertThat(result.riskLevel()).isEqualTo(RiskLevel.LOW);
        }

        @Test
        @DisplayName("Score 30–49 → MEDIUM (HIGH_AMOUNT sola = 30)")
        void score_medium() {
            FraudResult result = service.evaluate(buildEvent("user-r", new BigDecimal("1500.00"),
                    "retail", "US", BASE_TIME));
            assertThat(result.riskLevel()).isEqualTo(RiskLevel.MEDIUM);
        }

        @Test
        @DisplayName("Score 50–69 → HIGH (HIGH_AMOUNT + SUSPICIOUS_CATEGORY = 50)")
        void score_high() {
            FraudResult result = service.evaluate(buildEvent("user-r2", new BigDecimal("1500.00"),
                    "crypto", "US", BASE_TIME));
            assertThat(result.riskLevel()).isEqualTo(RiskLevel.HIGH);
        }

        @Test
        @DisplayName("Score ≥ 70 → CRITICAL (GEO_ANOMALY + HIGH_AMOUNT = 70)")
        void score_critical() {
            // Establecer historial de país
            service.evaluate(buildEvent("user-crit", new BigDecimal("100.00"),
                    "retail", "US", BASE_TIME));

            // Cambio de país + monto alto → 40 + 30 = 70
            FraudResult result = service.evaluate(buildEvent("user-crit", new BigDecimal("2000.00"),
                    "retail", "JP", BASE_TIME.plusMinutes(20)));

            assertThat(result.riskLevel()).isEqualTo(RiskLevel.CRITICAL);
            assertThat(result.score()).isGreaterThanOrEqualTo(70);
        }
    }
}

