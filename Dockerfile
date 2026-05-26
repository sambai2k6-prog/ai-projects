# syntax=docker/dockerfile:1
# ============================================================
# TalentFlow AI — Multi-Stage Dockerfile
# Requires Docker BuildKit (default on Docker Desktop 20+).
# The /root/.m2 cache is mounted as a BuildKit cache layer so
# Maven never re-downloads deps between builds.
# ============================================================

# ──────────────────────────────────────────────────────────
# Stage 1: Build
# ──────────────────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /build

# Copy parent POM first for dependency caching
COPY pom.xml ./pom.xml

# Copy all module POMs before source (cache-friendly layering)
COPY talentflow-core/pom.xml               talentflow-core/pom.xml
COPY talentflow-agent-sourcing/pom.xml     talentflow-agent-sourcing/pom.xml
COPY talentflow-agent-shortlisting/pom.xml talentflow-agent-shortlisting/pom.xml
COPY talentflow-agent-email/pom.xml        talentflow-agent-email/pom.xml
COPY talentflow-agent-interview/pom.xml    talentflow-agent-interview/pom.xml
COPY talentflow-agent-feedback/pom.xml     talentflow-agent-feedback/pom.xml
COPY talentflow-orchestrator/pom.xml       talentflow-orchestrator/pom.xml
COPY talentflow-app/pom.xml                talentflow-app/pom.xml

# Download all dependencies into the BuildKit cache volume.
# The cache is SHARED across builds so only the first build ever hits
# the network — all subsequent builds reuse it in seconds.
RUN --mount=type=cache,target=/root/.m2,id=talentflow-m2 \
    mvn dependency:go-offline -B --no-transfer-progress

# Copy all source code
COPY talentflow-core/src               talentflow-core/src
COPY talentflow-agent-sourcing/src     talentflow-agent-sourcing/src
COPY talentflow-agent-shortlisting/src talentflow-agent-shortlisting/src
COPY talentflow-agent-email/src        talentflow-agent-email/src
COPY talentflow-agent-interview/src    talentflow-agent-interview/src
COPY talentflow-agent-feedback/src     talentflow-agent-feedback/src
COPY talentflow-orchestrator/src       talentflow-orchestrator/src
COPY talentflow-app/src                talentflow-app/src

# Build — use the same BuildKit cache so no network access needed
RUN --mount=type=cache,target=/root/.m2,id=talentflow-m2 \
    mvn clean package -DskipTests -B --no-transfer-progress

# ──────────────────────────────────────────────────────────
# Stage 2: Runtime
# ──────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS runtime

RUN apk add --no-cache curl

# Non-root application user
RUN addgroup -S talentflow && adduser -S talentflow -G talentflow

WORKDIR /app

COPY --from=builder /build/talentflow-app/target/talentflow-app-*.jar app.jar

RUN mkdir -p /app/logs /etc/talentflow \
    && chown -R talentflow:talentflow /app /etc/talentflow

USER talentflow

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=10s --start-period=90s --retries=3 \
    CMD curl -f http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", \
    "-XX:+UseVirtualThreads", \
    "-XX:MaxRAMPercentage=75.0", \
    "-Djava.security.egd=file:/dev/./urandom", \
    "-Dspring.profiles.active=${SPRING_PROFILES_ACTIVE:-prod}", \
    "-jar", "app.jar"]
