package com.payflow.notification.consumer;

import com.payflow.common.event.FraudAlertEvent;
import com.payflow.common.event.TransactionEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
public class AlertConsumer {

    private static final Logger log = LoggerFactory.getLogger(AlertConsumer.class);

    private final SimpMessagingTemplate messagingTemplate;

    public AlertConsumer(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * Live-feed: every transaction is pushed to the dashboard in real-time.
     */
    @KafkaListener(
            topics = "transactions",
            groupId = "notification-tx",
            properties = {
                    "spring.json.value.default.type=com.payflow.common.event.TransactionEvent"
            }
    )
    public void onTransaction(TransactionEvent event) {
        log.debug("Broadcasting transaction {} to WebSocket", event.transactionId());
        messagingTemplate.convertAndSend("/topic/transactions", event);
    }

    /**
     * Fraud alerts: pushed instantly to the dashboard with high priority.
     */
    @KafkaListener(
            topics = "fraud-alerts",
            groupId = "notification-alerts",
            properties = {
                    "spring.json.value.default.type=com.payflow.common.event.FraudAlertEvent"
            }
    )
    public void onFraudAlert(FraudAlertEvent event) {
        log.warn("🔔 Broadcasting fraud alert {} [{}] to WebSocket",
                event.alertId(), event.riskLevel());
        messagingTemplate.convertAndSend("/topic/fraud-alerts", event);
    }
}

