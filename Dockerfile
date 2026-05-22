# ============================================================
# TalentFlow AI — Multi-Stage Dockerfile
# Stage 1: Build with Maven
# Stage 2: Run with minimal JRE
# ============================================================

# ──────────────────────────────────────────────────────────
# Stage 1: Build
# ──────────────────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /build

# Copy parent POM first for dependency caching
COPY pom.xml ./pom.xml

# Copy all module POMs for dependency resolution before source
COPY talentflow-core/pom.xml             talentflow-core/pom.xml
COPY talentflow-agent-sourcing/pom.xml   talentflow-agent-sourcing/pom.xml
COPY talentflow-agent-shortlisting/pom.xml talentflow-agent-shortlisting/pom.xml
COPY talentflow-agent-email/pom.xml      talentflow-agent-email/pom.xml
COPY talentflow-agent-interview/pom.xml  talentflow-agent-interview/pom.xml
COPY talentflow-agent-feedback/pom.xml   talentflow-agent-feedback/pom.xml
COPY talentflow-orchestrator/pom.xml     talentflow-orchestrator/pom.xml
COPY talentflow-app/pom.xml              talentflow-app/pom.xml

# Download dependencies (cached layer — only invalidated if pom.xml changes)
RUN mvn dependency:go-offline -B --no-transfer-progress

# Copy all source code
COPY talentflow-core/src             talentflow-core/src
COPY talentflow-agent-sourcing/src   talentflow-agent-sourcing/src
COPY talentflow-agent-shortlisting/src talentflow-agent-shortlisting/src
COPY talentflow-agent-email/src      talentflow-agent-email/src
COPY talentflow-agent-interview/src  talentflow-agent-interview/src
COPY talentflow-agent-feedback/src   talentflow-agent-feedback/src
COPY talentflow-orchestrator/src     talentflow-orchestrator/src
COPY talentflow-app/src              talentflow-app/src

# Build the project — skip tests in Docker build (run tests in CI separately)
RUN mvn clean package -DskipTests -B --no-transfer-progress

# ──────────────────────────────────────────────────────────
# Stage 2: Runtime
# ──────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS runtime

# Install curl for healthcheck
RUN apk add --no-cache curl

# Create non-root application user
RUN addgroup -S talentflow && adduser -S talentflow -G talentflow

WORKDIR /app

# Copy the executable JAR from the build stage
COPY --from=builder /build/talentflow-app/target/talentflow-app-*.jar app.jar

# Create directories for logs and credentials
RUN mkdir -p /app/logs /etc/talentflow \
    && chown -R talentflow:talentflow /app /etc/talentflow

USER talentflow

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=10s --start-period=90s --retries=3 \
    CMD curl -f http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", \
    "--enable-preview", \
    "-XX:+UseVirtualThreads", \
    "-XX:MaxRAMPercentage=75.0", \
    "-Djava.security.egd=file:/dev/./urandom", \
    "-Dspring.profiles.active=${SPRING_PROFILES_ACTIVE:prod}", \
    "-jar", "app.jar"]
