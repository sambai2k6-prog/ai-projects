# DEVOPS.md — Configuration, Docker Compose & Environment Variables

> **Load this file when:** writing application.properties, docker-compose.yml,
> .env files, or any infrastructure/deployment configuration.

---

## `application.properties`
Location: `talentflow-app/src/main/resources/application.properties`

```properties
spring.application.name=talentflow-ai

# ── PostgreSQL ────────────────────────────────────────────────────────────────
spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5432/talentflow}
spring.datasource.username=${DB_USER:talentflow}
spring.datasource.password=${DB_PASSWORD:talentflow}
spring.datasource.driver-class-name=org.postgresql.Driver
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.open-in-view=false
spring.flyway.enabled=true
spring.flyway.locations=classpath:db/migration
spring.flyway.baseline-on-migrate=true

# ── Redis ─────────────────────────────────────────────────────────────────────
spring.data.redis.host=${REDIS_HOST:localhost}
spring.data.redis.port=${REDIS_PORT:6379}

# ── Kafka ─────────────────────────────────────────────────────────────────────
spring.kafka.bootstrap-servers=${KAFKA_BROKERS:localhost:9092}
spring.kafka.consumer.group-id=talentflow-main
spring.kafka.consumer.auto-offset-reset=earliest
spring.kafka.consumer.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer
spring.kafka.consumer.value-deserializer=org.springframework.kafka.support.serializer.JsonDeserializer
spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer
spring.kafka.producer.value-serializer=org.springframework.kafka.support.serializer.JsonSerializer
spring.kafka.properties.spring.json.trusted.packages=com.talentflow.core.event

# ── Spring AI — Anthropic Claude ──────────────────────────────────────────────
spring.ai.anthropic.api-key=${ANTHROPIC_API_KEY}
spring.ai.anthropic.chat.options.model=claude-sonnet-4-20250514
spring.ai.anthropic.chat.options.max-tokens=4096
spring.ai.anthropic.chat.options.temperature=0.2

# ── Spring AI — OpenAI Embeddings ─────────────────────────────────────────────
spring.ai.openai.api-key=${OPENAI_API_KEY}
spring.ai.openai.embedding.options.model=text-embedding-3-large

# ── Spring AI — pgvector ──────────────────────────────────────────────────────
spring.ai.vectorstore.pgvector.index-type=HNSW
spring.ai.vectorstore.pgvector.distance-type=COSINE_DISTANCE
spring.ai.vectorstore.pgvector.dimensions=1536
spring.ai.vectorstore.pgvector.initialize-schema=false

# ── Google APIs ───────────────────────────────────────────────────────────────
google.oauth2.client-id=${GOOGLE_CLIENT_ID}
google.oauth2.client-secret=${GOOGLE_CLIENT_SECRET}
google.service-account.credentials-path=${GOOGLE_SA_CREDENTIALS_PATH:/secrets/google-sa.json}
google.calendar.enabled=true
google.gmail.sender=${GMAIL_SENDER:recruit@company.com}

# ── Daily.co ──────────────────────────────────────────────────────────────────
dailyco.api-key=${DAILY_CO_API_KEY}
dailyco.api-url=https://api.daily.co/v1

# ── AssemblyAI ────────────────────────────────────────────────────────────────
assemblyai.api-key=${ASSEMBLYAI_API_KEY}
assemblyai.realtime-url=wss://api.assemblyai.com/v2/realtime/ws

# ── Quartz ────────────────────────────────────────────────────────────────────
spring.quartz.job-store-type=jdbc
spring.quartz.jdbc.initialize-schema=always
spring.quartz.properties.org.quartz.threadPool.threadCount=10

# ── Platform search API keys ──────────────────────────────────────────────────
github.api.token=${GITHUB_API_TOKEN}
linkedin.api.token=${LINKEDIN_API_TOKEN}
stackoverflow.api.key=${STACKOVERFLOW_API_KEY}

# ── JMIX ─────────────────────────────────────────────────────────────────────
jmix.security.oauth2.enabled=true
jmix.ui.login-path=/login
jmix.core.fetch-plans-config=com/talentflow/app/fetch-plans.xml

# ── SpringDoc OpenAPI ─────────────────────────────────────────────────────────
springdoc.api-docs.path=/api-docs
springdoc.swagger-ui.path=/swagger-ui.html

# ── Resilience4j ──────────────────────────────────────────────────────────────
resilience4j.circuitbreaker.instances.platformSearch.slidingWindowSize=10
resilience4j.circuitbreaker.instances.platformSearch.failureRateThreshold=50
resilience4j.circuitbreaker.instances.platformSearch.waitDurationInOpenState=30s
resilience4j.retry.instances.platformSearch.maxAttempts=3
resilience4j.retry.instances.platformSearch.waitDuration=1s
resilience4j.retry.instances.platformSearch.enableExponentialBackoff=true

# ── Virtual threads (Java 21) ─────────────────────────────────────────────────
spring.threads.virtual.enabled=true
```

---

## `.env.example`

```dotenv
# Database
DB_URL=jdbc:postgresql://localhost:5432/talentflow
DB_USER=talentflow
DB_PASSWORD=change_me_in_production

# Redis
REDIS_HOST=localhost
REDIS_PORT=6379

# Kafka
KAFKA_BROKERS=localhost:9092

# AI APIs
ANTHROPIC_API_KEY=sk-ant-...
OPENAI_API_KEY=sk-...

# Google
GOOGLE_CLIENT_ID=...
GOOGLE_CLIENT_SECRET=...
GOOGLE_SA_CREDENTIALS_PATH=/secrets/google-sa.json
GMAIL_SENDER=recruit@yourcompany.com

# Video & Transcription
DAILY_CO_API_KEY=...
ASSEMBLYAI_API_KEY=...

# Platform Sourcing
GITHUB_API_TOKEN=ghp_...
LINKEDIN_API_TOKEN=...
STACKOVERFLOW_API_KEY=...
```

---

## `docker-compose.yml`

```yaml
version: '3.9'

services:
  postgres:
    image: pgvector/pgvector:pg16
    container_name: talentflow-postgres
    environment:
      POSTGRES_DB: talentflow
      POSTGRES_USER: ${DB_USER:-talentflow}
      POSTGRES_PASSWORD: ${DB_PASSWORD:-talentflow}
    ports:
      - "5432:5432"
    volumes:
      - pgdata:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U talentflow"]
      interval: 10s
      timeout: 5s
      retries: 5

  redis:
    image: redis:7-alpine
    container_name: talentflow-redis
    ports:
      - "6379:6379"
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 10s

  zookeeper:
    image: confluentinc/cp-zookeeper:7.6.0
    container_name: talentflow-zookeeper
    environment:
      ZOOKEEPER_CLIENT_PORT: 2181
      ZOOKEEPER_TICK_TIME: 2000

  kafka:
    image: confluentinc/cp-kafka:7.6.0
    container_name: talentflow-kafka
    depends_on: [zookeeper]
    environment:
      KAFKA_BROKER_ID: 1
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://localhost:9092
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: "true"
    ports:
      - "9092:9092"
    healthcheck:
      test: ["CMD", "kafka-broker-api-versions", "--bootstrap-server", "localhost:9092"]
      interval: 15s

  kafka-ui:
    image: provectuslabs/kafka-ui:latest
    container_name: talentflow-kafka-ui
    depends_on: [kafka]
    environment:
      KAFKA_CLUSTERS_0_NAME: local
      KAFKA_CLUSTERS_0_BOOTSTRAPSERVERS: kafka:9092
    ports:
      - "8090:8080"

  app:
    build: .
    container_name: talentflow-app
    depends_on:
      postgres: { condition: service_healthy }
      redis:    { condition: service_healthy }
      kafka:    { condition: service_healthy }
    env_file: .env
    ports:
      - "8080:8080"
    volumes:
      - ./secrets:/secrets:ro

volumes:
  pgdata:
```

---

## MAVEN WRAPPER SETUP

```bash
# Initialise Maven wrapper
mvn wrapper:wrapper

# Build all modules
./mvnw clean install -DskipTests

# Run the app
./mvnw spring-boot:run -pl talentflow-app

# Run Flyway migrations only
./mvnw flyway:migrate -pl talentflow-core

# Run tests with Testcontainers
./mvnw verify -pl talentflow-agent-sourcing
```
