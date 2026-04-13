# PayFlow — Real-Time Fraud Detection System

A distributed payment processing system that detects fraudulent transactions in real time using **Apache Kafka**, **Spring Boot** microservices, and an **Angular** live dashboard.

---

## Architecture

```
┌─────────────────────────────────────────────────────────┐
│                    Angular Dashboard                      │
│              (live feed + fraud alerts)                   │
└──────────────────────┬──────────────────────────────────┘
                       │ REST / WebSocket (STOMP)
                       ▼
           ┌───────────────────────┐
           │      API Gateway       │  :8080
           │    (Spring Boot)       │
           └──────────┬────────────┘
                      │ Kafka Producer
                      ▼
        ┌─────────────────────────────────┐
        │          Apache Kafka            │
        │  • transactions                  │
        │  • fraud-alerts                  │
        │  • notifications                  │
        └────┬──────────────┬─────────────┘
             │              │
             ▼              ▼
   ┌──────────────┐  ┌──────────────────┐
   │  Transaction  │  │  Fraud Detector  │
   │   Service     │  │    Service       │
   │  (Consumer)   │  │  (Scoring rules) │
   └──────┬───────┘  └────────┬─────────┘
          │                   │ fraud-alerts topic
          ▼                   ▼
   ┌──────────────┐  ┌──────────────────┐
   │  PostgreSQL  │  │   Notification   │
   │  (payflow)   │  │     Service      │◄── WebSocket push
   └──────────────┘  └──────────────────┘
```

---

## Tech Stack

| Layer | Technology |
|---|---|
| Frontend | Angular 21 |
| API | Spring Boot 3 (Java 21) |
| Messaging | Apache Kafka (KRaft mode) |
| Database | PostgreSQL 16 |
| Real-time | Spring WebSocket (STOMP) |
| Containers | Docker Compose |

---

## Getting Started

### Prerequisites

- [Docker](https://www.docker.com/) and Docker Compose
- That's it — no local JDK or Node.js required

### Run

```bash
docker compose up --build
```

All services start automatically with health checks ensuring correct startup order.

| Service | URL |
|---|---|
| **Dashboard** | http://localhost:4200 |
| **API Gateway** | http://localhost:8080 |
| **Kafka UI** | http://localhost:9090 |
| Transaction Service | http://localhost:8081 |
| Fraud Detector | http://localhost:8082 |
| Notification Service | http://localhost:8083 |

---

## Services

### API Gateway `:8080`
Entry point for all client requests. Receives transactions, publishes them to the `transactions` Kafka topic and persists them to PostgreSQL.

**Endpoints**

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/transactions` | Submit a new transaction |
| `GET` | `/api/transactions` | Get last 50 transactions |
| `GET` | `/api/transactions/{id}` | Get transaction by ID |
| `GET` | `/api/fraud-alerts` | Get recent fraud alerts |

**Request body**
```json
{
  "userId": "user-001",
  "amount": 1500.00,
  "currency": "USD",
  "merchantName": "Amazon",
  "merchantCategory": "retail",
  "country": "US",
  "latitude": 40.7128,
  "longitude": -74.0060,
  "cardLast4": "4532"
}
```

**Response**
```json
{
  "transactionId": "uuid",
  "status": "ACCEPTED",
  "message": "Transaction submitted for processing"
}
```

---

### Transaction Service `:8081`
Consumes from the `transactions` topic and persists transaction records to PostgreSQL.

---

### Fraud Detector `:8082`
Consumes from the `transactions` topic, runs scoring rules, and publishes alerts to the `fraud-alerts` topic when suspicious activity is detected.

**Scoring Rules**

| Rule | Condition | Score |
|---|---|---|
| **Velocity** | > 5 transactions per minute per user | +35 |
| **High Amount** | Transaction > $1,000 | +30 |
| **Geo Anomaly** | Country change in < 1 hour | +40 |
| **Suspicious Category** | `gambling`, `crypto`, `adult`, `money_transfer` | +20 |

**Risk Levels**

| Score | Level |
|---|---|
| 0–29 | 🟢 LOW |
| 30–49 | 🟡 MEDIUM |
| 50–69 | 🟠 HIGH |
| 70+ | 🔴 CRITICAL |

---

### Notification Service `:8083`
Consumes from the `fraud-alerts` topic and pushes alerts to connected WebSocket clients in real time.

**WebSocket endpoint:** `ws://localhost:8083/ws`  
**STOMP topic:** `/topic/alerts`

---

## Load Test

A bash script is included to simulate realistic transaction traffic and trigger fraud rules:

```bash
# Default: 100 transactions, 100ms apart
./scripts/load-test.sh

# Custom: 200 transactions, 50ms apart
./scripts/load-test.sh 200 50
```

The script generates a mix of:
- **80%** normal transactions ($5–$500)
- **15%** high-value transactions ($1,000–$5,000)
- **5%** suspicious transactions ($5,000–$20,000)

Across multiple users, countries, and merchant categories designed to trigger the fraud scoring rules.

---

## Project Structure

```
transactional-fraud/
├── backend/
│   ├── api-gateway/          # REST entry point + Kafka producer
│   ├── transaction-service/  # Kafka consumer → PostgreSQL
│   ├── fraud-detector/       # Fraud scoring + alert producer
│   ├── notification-service/ # WebSocket push notifications
│   └── common/               # Shared entities, events, repositories
├── frontend/                 # Angular dashboard
├── infra/
│   └── postgres/init.sql     # DB schema
├── scripts/
│   └── load-test.sh          # Traffic generator
└── docker-compose.yml
```

---

## Kafka Topics

| Topic | Partitions | Producers | Consumers |
|---|---|---|---|
| `transactions` | 4 | API Gateway | Transaction Service, Fraud Detector |
| `fraud-alerts` | 2 | Fraud Detector | Notification Service |
| `notifications` | 2 | Notification Service | — |

You can inspect topics, consumer group lag and message throughput in real time at **Kafka UI** → http://localhost:9090.
