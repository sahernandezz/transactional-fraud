# PayFlow — Sistema de Detección de Fraude en Tiempo Real

[![License: CC BY-NC 4.0](https://img.shields.io/badge/License-CC%20BY--NC%204.0-lightgrey.svg)](./LICENSE)

Sistema distribuido de procesamiento de pagos que detecta transacciones fraudulentas en tiempo real usando **Apache Kafka**, microservicios **Spring Boot** y un dashboard **Angular** con actualizaciones en vivo.

---

## Arquitectura

```
┌─────────────────────────────────────────────────────────┐
│                   Dashboard Angular                       │
│           (feed en vivo + alertas de fraude)              │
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
        │  • transactions  (4 particiones) │
        │  • fraud-alerts  (2 particiones) │
        │  • notifications (2 particiones) │
        └────┬──────────────┬─────────────┘
             │              │
             ▼              ▼
   ┌──────────────┐  ┌──────────────────┐
   │  Transaction  │  │  Fraud Detector  │
   │   Service     │  │    Service       │
   │  (Consumer)   │  │  (Reglas scoring)│
   └──────┬───────┘  └────────┬─────────┘
          │                   │ topic fraud-alerts
          ▼                   ▼
   ┌──────────────┐  ┌──────────────────┐
   │  PostgreSQL  │  │   Notification   │
   │  (payflow)   │  │     Service      │◄── WebSocket push
   └──────────────┘  └──────────────────┘
```

---

## Stack Tecnológico

| Capa | Tecnología |
|---|---|
| Frontend | Angular 21 |
| API | Spring Boot 3 (Java 21) |
| Mensajería | Apache Kafka (modo KRaft) |
| Base de datos | PostgreSQL 16 |
| Tiempo real | Spring WebSocket (STOMP) |
| Contenedores | Docker Compose |

---

## Cómo ejecutar

### Requisitos previos

- [Docker](https://www.docker.com/) y Docker Compose
- Nada más — no se necesita JDK ni Node.js instalado localmente

### Levantar el sistema

```bash
docker compose up --build
```

Todos los servicios inician automáticamente en el orden correcto gracias a los health checks.

| Servicio | URL |
|---|---|
| **Dashboard** | http://localhost:4200 |
| **API Gateway** | http://localhost:8080 |
| **Kafka UI** | http://localhost:9090 |
| Transaction Service | http://localhost:8081 |
| Fraud Detector | http://localhost:8082 |
| Notification Service | http://localhost:8083 |

---

## Servicios

### API Gateway `:8080`
Punto de entrada para todas las solicitudes del cliente. Recibe transacciones, las publica en el topic `transactions` de Kafka y las persiste en PostgreSQL.

**Endpoints**

| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/api/transactions` | Enviar una nueva transacción |
| `GET` | `/api/transactions` | Obtener las últimas 50 transacciones |
| `GET` | `/api/transactions/{id}` | Obtener una transacción por ID |
| `GET` | `/api/fraud-alerts` | Obtener las alertas de fraude recientes |

**Cuerpo del request**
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

**Respuesta**
```json
{
  "transactionId": "uuid",
  "status": "ACCEPTED",
  "message": "Transaction submitted for processing"
}
```

---

### Transaction Service `:8081`
Consume del topic `transactions` y persiste los registros en PostgreSQL.

---

### Fraud Detector `:8082`
Consume del topic `transactions`, aplica reglas de scoring y publica alertas en el topic `fraud-alerts` cuando detecta actividad sospechosa.

**Reglas de scoring**

| Regla | Condición | Puntos |
|---|---|---|
| **Velocidad** | Más de 5 transacciones por minuto por usuario | +35 |
| **Monto alto** | Transacción mayor a $1,000 | +30 |
| **Anomalía geográfica** | Cambio de país en menos de 1 hora | +40 |
| **Categoría sospechosa** | `gambling`, `crypto`, `adult`, `money_transfer` | +20 |

**Niveles de riesgo**

| Puntaje | Nivel |
|---|---|
| 0–29 | 🟢 LOW |
| 30–49 | 🟡 MEDIUM |
| 50–69 | 🟠 HIGH |
| 70+ | 🔴 CRITICAL |

---

### Notification Service `:8083`
Consume del topic `fraud-alerts` y envía las alertas a los clientes WebSocket conectados en tiempo real.

**Endpoint WebSocket:** `ws://localhost:8083/ws`  
**Topic STOMP:** `/topic/alerts`

---

## Prueba de carga

Se incluye un script bash para simular tráfico realista y disparar las reglas de fraude:

```bash
# Por defecto: 100 transacciones, 100ms de intervalo
./scripts/load-test.sh

# Personalizado: 200 transacciones, 50ms de intervalo
./scripts/load-test.sh 200 50
```

El script genera una mezcla de:
- **80%** transacciones normales ($5–$500)
- **15%** transacciones de monto alto ($1,000–$5,000)
- **5%** transacciones sospechosas ($5,000–$20,000)

Con múltiples usuarios, países y categorías diseñadas para activar las reglas de scoring.

---

## Tests unitarios

Los tests están organizados por módulo y cubren la lógica de negocio principal:

```bash
# Ejecutar todos los tests
cd backend && ./gradlew test

# Ejecutar solo los tests del fraud-detector
./gradlew :fraud-detector:test

# Ejecutar solo los tests del api-gateway
./gradlew :api-gateway:test
```

| Módulo | Clase de test | Qué verifica |
|---|---|---|
| `fraud-detector` | `FraudScoringServiceTest` | Las 4 reglas de detección, niveles de riesgo, aislamiento por usuario |
| `fraud-detector` | `FraudConsumerTest` | No alerta en LOW, persiste y publica en MEDIUM/HIGH/CRITICAL |
| `api-gateway` | `TransactionControllerTest` | Endpoints REST: 202, 200, 404 |
| `api-gateway` | `TransactionProducerServiceTest` | Topic correcto, userId como clave de partición |

---

## Estructura del proyecto

```
transactional-fraud/
├── backend/
│   ├── api-gateway/          # Punto de entrada REST + Kafka producer
│   ├── transaction-service/  # Kafka consumer → PostgreSQL
│   ├── fraud-detector/       # Scoring de fraude + productor de alertas
│   ├── notification-service/ # Notificaciones en tiempo real (WebSocket)
│   └── common/               # Entidades, eventos y repositorios compartidos
├── frontend/                 # Dashboard Angular
├── infra/
│   └── postgres/init.sql     # Esquema de base de datos
├── scripts/
│   └── load-test.sh          # Generador de tráfico simulado
├── docker-compose.yml
└── LICENSE
```

---

## Topics de Kafka

| Topic | Particiones | Productor | Consumidores |
|---|---|---|---|
| `transactions` | 4 | API Gateway | Transaction Service, Fraud Detector |
| `fraud-alerts` | 2 | Fraud Detector | Notification Service |
| `notifications` | 2 | Notification Service | — |

Podés inspeccionar los topics, el lag de consumer groups y el throughput en tiempo real en **Kafka UI** → http://localhost:9090.

---

## Licencia

Este proyecto está bajo la licencia [MIT](LICENSE). Podés usar, modificar y distribuir el código libremente, **siempre que se cite la fuente original** (ver `LICENSE` para los detalles de atribución).
