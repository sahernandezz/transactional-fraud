# ── Stage 1: Build all modules ───────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app

COPY gradlew gradlew.bat ./
COPY gradle/ gradle/
RUN chmod +x gradlew && ./gradlew --version

COPY build.gradle.kts settings.gradle.kts gradle.properties ./
COPY common/ common/
COPY api-gateway/ api-gateway/
COPY transaction-service/ transaction-service/
COPY fraud-detector/ fraud-detector/
COPY notification-service/ notification-service/

RUN ./gradlew bootJar --no-daemon -x test -PjavaVersion=21

# ── Stage 2: API Gateway ────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS api-gateway
WORKDIR /app
COPY --from=builder /app/api-gateway/build/libs/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

# ── Stage 2: Transaction Service ─────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS transaction-service
WORKDIR /app
COPY --from=builder /app/transaction-service/build/libs/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]

# ── Stage 2: Fraud Detector ─────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS fraud-detector
WORKDIR /app
COPY --from=builder /app/fraud-detector/build/libs/*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]

# ── Stage 2: Notification Service ────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS notification-service
WORKDIR /app
COPY --from=builder /app/notification-service/build/libs/*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]


