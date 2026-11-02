# ═══════════════════════════════════════════════════
# OENEXA™ — Multi-stage Dockerfile Template
# ═══════════════════════════════════════════════════

# ── Stage 1: Build ──
FROM eclipse-temurin:25-jdk-alpine AS builder
WORKDIR /app

COPY . .

ARG SERVICE_NAME
RUN chmod +x gradlew && \
    ./gradlew :${SERVICE_NAME}:bootJar -x test --no-daemon

# ── Stage 2: Runtime ──
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

# Security: Create non-root user
RUN addgroup -g 1001 oenexa && \
    adduser -u 1001 -G oenexa -s /bin/sh -D oenexa

ARG SERVICE_NAME
COPY --from=builder /app/${SERVICE_NAME}/build/libs/*.jar app.jar

USER oenexa

EXPOSE ${SERVER_PORT:-8080}

ENTRYPOINT ["java", \
    "-XX:+UseZGC", \
    "-XX:MaxRAMPercentage=75.0", \
    "-Djava.security.egd=file:/dev/./urandom", \
    "-jar", "app.jar"]
