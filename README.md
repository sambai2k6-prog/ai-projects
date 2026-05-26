# TalentFlow AI — Multi-Agent HR Recruitment Platform

> End-to-end AI-powered recruitment pipeline: from job description to scored candidate feedback — fully automated, fully auditable.

---

## Overview

TalentFlow AI is a production-grade, multi-agent recruitment automation platform. 
It takes a job description as input and autonomously sources candidates, shortlists the best matches, schedules video interviews, conducts AI-assisted live interviews, and generates structured feedback reports — all coordinated through an event-driven Apache Kafka pipeline.

```
Job Description
      │
      ▼
┌─────────────────┐     Kafka      ┌──────────────────────┐     Kafka      ┌─────────────────────┐
│  Agent 1        │ ─────────────► │  Agent 2             │ ─────────────► │  Agent 3            │
│  Sourcing       │                │  Shortlisting        │                │  Email Scheduling   │
│  20 candidates  │                │  Top 5 by pgvector   │                │  3 invitations sent │
└─────────────────┘                └──────────────────────┘                └─────────────────────┘
                                                                                      │
                                                                              Quartz Trigger
                                                                                      │
                                                                                      ▼
                                                                         ┌─────────────────────┐
                                                                         │  Agent 4            │
                                                                         │  Live Interview     │
                                                                         │  + Transcription    │
                                                                         └─────────────────────┘
                                                                                      │
                                                                                   Kafka
                                                                                      │
                                                                                      ▼
                                                                         ┌─────────────────────┐
                                                                         │  Agent 5            │
                                                                         │  Feedback Report    │
                                                                         │  PDF + Scores       │
                                                                         └─────────────────────┘
```

---


## Technology Stack

| Layer | Technology |
|-------|-----------|
| Language | Java 21 (virtual threads) |
| Framework | JMIX 2.3.4 + Spring Boot 3.2.10 |
| AI / LLM | Spring AI 1.0.3 · Anthropic Claude (claude-sonnet-4) |
| Embeddings | OpenAI text-embedding-3-large |
| Vector Search | pgvector 0.7 on PostgreSQL 16 |
| Event Bus | Apache Kafka 3.7 (Confluent) |
| Scheduling | Quartz 2.3 |
| BPM | Flowable 7.2 |
| Video | Daily.co REST API |
| Transcription | AssemblyAI WebSocket |
| Email / Calendar | Google Gmail + Calendar APIs (service account) |
| UI | JMIX Vaadin 24 FlowUI |
| Cache | Redis 7 |
| Resilience | Resilience4j 2.2 (circuit breaker + retry) |
| Build | Maven 3.9 multi-module |
| Containers | Docker + Docker Compose |

---

## Project Structure

```
talentflow-ai/                          ← Maven parent POM
├── talentflow-core/                    ← Shared: entities, events, repos, Flyway
├── talentflow-agent-sourcing/          ← Agent 1: candidate sourcing
├── talentflow-agent-shortlisting/      ← Agent 2: pgvector shortlisting
├── talentflow-agent-email/             ← Agent 3: scheduling & email
├── talentflow-agent-interview/         ← Agent 4: live interview conductor
├── talentflow-agent-feedback/          ← Agent 5: scoring & PDF report
├── talentflow-orchestrator/            ← Kafka state machine + BPM delegates
├── talentflow-app/                     ← JMIX UI + Spring Boot entry point
├── docker-compose.yml                  ← Infrastructure services
├── docker-compose.dev.yml              ← Dev override (pre-built JAR)
├── Dockerfile                          ← Production multi-stage build
├── Dockerfile.dev                      ← Dev image (copies local JAR)
└── start-dev.ps1                       ← Windows one-shot build & run script
```

### Module Responsibilities

| Module | Responsibility |
|--------|---------------|
| `talentflow-core` | JPA entities (12), Spring Data repos (12), Flyway migrations (V1–V16), Kafka event records, `@AgentAction` annotation, JPA converters |
| `talentflow-agent-sourcing` | Claude extracts keywords → parallel search across GitHub, LinkedIn, AngelList, Stack Overflow using Java 21 virtual threads → top 20 candidates |
| `talentflow-agent-shortlisting` | OpenAI embeddings + pgvector cosine similarity against benchmark profiles + skills overlap scoring → top 5 |
| `talentflow-agent-email` | Daily.co video room creation → Google Calendar event → Gmail invitation → top 3 candidates |
| `talentflow-agent-interview` | Quartz-triggered at scheduled time → AssemblyAI real-time transcription → Claude generates follow-up questions → WebSocket to UI |
| `talentflow-agent-feedback` | Claude scores transcript on 4 dimensions (communication, accuracy, confidence, team player) → JMIX Reports PDF |
| `talentflow-orchestrator` | Kafka listeners drive the pipeline state machine; Flowable BPM delegate beans; AOP audit logging |
| `talentflow-app` | JMIX Vaadin UI (6 screens), REST controllers (SpringDoc), WebSocket config, Spring Boot main class, security roles |

---

## Kafka Topics

| Topic | Producer | Consumer |
|-------|----------|---------|
| `talent.candidates.sourced` | Agent 1 (Sourcing) | Orchestrator → Agent 2 |
| `talent.candidates.shortlisted` | Agent 2 (Shortlisting) | Orchestrator → Agent 3 |
| `talent.interviews.scheduled` | Agent 3 (Email) | Orchestrator → Quartz setup |
| `talent.interview.completed` | Agent 4 (Interview) | Agent 5 + Orchestrator |
| `talent.feedback.ready` | Agent 5 (Feedback) | Orchestrator → notify recruiter |

---

## Prerequisites

| Requirement | Minimum Version |
|-------------|----------------|
| JDK | 21 |
| Maven | 3.9 |
| Docker Desktop | 4.x |
| Git | 2.x |

**API keys required:**

| Service | Purpose | Get it at |
|---------|---------|-----------|
| Anthropic | Claude LLM for all agents | [console.anthropic.com](https://console.anthropic.com) |
| OpenAI | text-embedding-3-large for pgvector | [platform.openai.com](https://platform.openai.com) |
| Daily.co | Video room creation | [dashboard.daily.co](https://dashboard.daily.co) |
| AssemblyAI | Real-time interview transcription | [www.assemblyai.com](https://www.assemblyai.com) |
| GitHub | Candidate search (sourcing) | [github.com/settings/tokens](https://github.com/settings/tokens) |
| Google (service account) | Gmail + Calendar integration | [console.cloud.google.com](https://console.cloud.google.com) |

---

## Quick Start

### 1. Clone & configure

```bash
git clone <repo-url>
cd talentflow-ai
cp .env.example .env
```

Edit `.env` and fill in your API keys:

```env
ANTHROPIC_API_KEY=sk-ant-...
OPENAI_API_KEY=sk-...
DAILYCO_API_KEY=...
ASSEMBLYAI_API_KEY=...
GITHUB_API_TOKEN=ghp_...
GMAIL_FROM=recruiter@yourdomain.com
GOOGLE_CREDENTIALS_PATH=/etc/talentflow/google-credentials.json
```

Place your Google service account JSON at the path referenced by `GOOGLE_CREDENTIALS_PATH`.

### 2. Start infrastructure

```bash
docker compose up -d
```

This starts **PostgreSQL 16 + pgvector**, **Redis 7**, **Apache Kafka**, and **Kafka UI** (no app build involved).

Verify everything is healthy:
```bash
docker compose ps
```

### 3. Build the project

```bash
mvn clean package -DskipTests
```

Build takes ~25 seconds on a warm Maven cache.

### 4. Run the application

**Option A — Maven (recommended for dev):**
```bash
mvn spring-boot:run -pl talentflow-app
```

**Option B — fat JAR (always works on Windows):**
```bash
java -jar talentflow-app/target/talentflow-app-1.0.0-SNAPSHOT.jar
```

**Option C — PowerShell script (build + load .env + run):**
```powershell
.\start-dev.ps1              # full build then run
.\start-dev.ps1 -SkipBuild   # reuse last JAR, just restart
```

**Option D — full Docker stack:**
```bash
docker compose --profile app up -d --build
```

### 5. Access the application

| URL | Description |
|-----|-------------|
| http://localhost:8080 | TalentFlow AI — JMIX UI |
| http://localhost:8080/swagger-ui.html | REST API documentation |
| http://localhost:8090 | Kafka UI (topic browser) |

Default JMIX credentials: `admin` / `admin`

---

## Development Workflow

### Recommended dev loop

```bash
# Terminal 1 — infrastructure (start once, leave running)
docker compose up -d

# Terminal 2 — app with live reload
mvn spring-boot:run -pl talentflow-app
```

After code changes to a module other than `talentflow-app`:
```bash
mvn install -DskipTests -pl talentflow-<module> && mvn spring-boot:run -pl talentflow-app
```

### Windows-specific notes

- `mvn spring-boot:run` is configured with `spring-boot.run.fork=false` to avoid `CreateProcess error=206` (Windows 32 KB command-line limit from large classpaths).
- The fat JAR approach (`java -jar`) always works regardless of classpath size because all deps live inside `BOOT-INF/lib/` within the JAR.

### Docker build (first time — slow, subsequent — fast)

The production `Dockerfile` uses Docker BuildKit cache mounts so the Maven `.m2` directory is preserved between image builds:

```bash
# First build — downloads all dependencies (~5–10 min depending on network)
docker compose --profile app up -d --build

# Subsequent builds — reuses cached .m2, takes ~30 sec
docker compose --profile app up -d --build
```

### Dev container (fastest container iteration)

```bash
mvn package -DskipTests                                       # build JAR locally (~25 s)
docker compose -f docker-compose.yml \
               -f docker-compose.dev.yml \
               --profile app up -d --build app               # Docker build = ~5 s (just copies JAR)
```

---

## Environment Variables Reference

| Variable | Default | Description |
|----------|---------|-------------|
| `DB_URL` | `jdbc:postgresql://postgres:5432/talentflowdb` | PostgreSQL JDBC URL |
| `DB_USER` | `talentflow` | Database username |
| `DB_PASSWORD` | `talentflow` | Database password |
| `KAFKA_BOOTSTRAP` | `kafka:29092` | Kafka bootstrap servers |
| `REDIS_HOST` | `redis` | Redis hostname |
| `REDIS_PORT` | `6379` | Redis port |
| `ANTHROPIC_API_KEY` | — | Anthropic API key (required) |
| `OPENAI_API_KEY` | — | OpenAI API key for embeddings (required) |
| `DAILYCO_API_KEY` | — | Daily.co API key for video rooms |
| `ASSEMBLYAI_API_KEY` | — | AssemblyAI API key for transcription |
| `GITHUB_API_TOKEN` | — | GitHub personal access token for candidate search |
| `GMAIL_FROM` | — | Sender email address for interview invitations |
| `GOOGLE_CREDENTIALS_PATH` | `/etc/talentflow/google-credentials.json` | Path to Google service account JSON |
| `SPRING_PROFILES_ACTIVE` | `dev` | Active Spring profile (`dev` / `prod`) |

---

## Database

PostgreSQL 16 with the pgvector extension. Schema is managed by **Flyway** (migrations V1–V16 in `talentflow-core/src/main/resources/db/migration`).

The database is initialised automatically on first startup. Three PostgreSQL extensions are enabled:

```sql
CREATE EXTENSION IF NOT EXISTS vector;      -- pgvector for embeddings
CREATE EXTENSION IF NOT EXISTS "uuid-ossp"; -- UUID generation
CREATE EXTENSION IF NOT EXISTS pg_trgm;     -- text similarity search
```

**Key tables:**

| Table | Description |
|-------|-------------|
| `job_descriptions` | Open roles with required skills |
| `candidates` | Sourced candidate profiles |
| `candidate_embeddings` | OpenAI vector embeddings (1536-dim) |
| `benchmark_profiles` | Reference profiles for shortlisting |
| `shortlists` | Scored shortlist per job |
| `interview_schedules` | Scheduled interview slots |
| `interview_sessions` | Live session records + transcript |
| `feedback_reports` | Final scored reports per candidate |
| `pipeline_runs` | End-to-end pipeline execution tracking |
| `agent_audit_logs` | AOP-captured audit trail for every agent action |

---

## UI Screens

| Screen | Path | Description |
|--------|------|-------------|
| Job Description List | `/job-descriptions` | Create and manage open roles; trigger pipeline |
| Candidate Browser | `/candidates` | Browse sourced and shortlisted candidates |
| Shortlist Review | `/shortlists` | Recruiter review + approve/reject shortlist |
| Interview Schedule | `/interview-schedules` | View scheduled interviews, join video rooms |
| Live Interview Monitor | `/interview-monitor` | Real-time transcript feed via WebSocket |
| Feedback Reports | `/feedback-reports` | Browse and download scored PDF reports |

---

## REST API

Full OpenAPI 3.0 specification available at `http://localhost:8080/swagger-ui.html`.

Key endpoints:

```
POST   /api/pipeline/start          Start a new recruitment pipeline for a job
GET    /api/pipeline/{jobId}/status  Get current pipeline stage and status
GET    /api/candidates/{jobId}       List candidates for a job
GET    /api/shortlist/{jobId}        Get shortlisted candidates
POST   /api/shortlist/{jobId}/approve  Recruiter approves shortlist → triggers scheduling
GET    /api/feedback/{candidateId}   Get feedback report for a candidate
```

---

## Architecture Decisions

**Why Kafka instead of direct service calls?**
Kafka decouples agents completely. If the shortlisting agent is slow or temporarily down, the sourcing agent's results are durably queued. Each agent can be scaled, restarted, or replaced independently.

**Why pgvector for shortlisting?**
Cosine similarity on OpenAI embeddings captures semantic fit (not just keyword matching). A candidate who describes "building distributed systems" is matched to a JD that says "microservices architecture" without any keyword overlap.

**Why Java 21 virtual threads for sourcing?**
The sourcing agent calls 4 external platforms concurrently (GitHub, LinkedIn, AngelList, Stack Overflow). Virtual threads let all 4 calls run in parallel with zero thread-pool configuration and near-zero overhead compared to traditional thread pools.

**Why Flowable BPM?**
The recruitment pipeline has a human-in-the-loop step (recruiter approval of the shortlist). Flowable models this as a BPMN `userTask`, giving the recruiter a task inbox and enabling future process extensions (e.g., multiple approval rounds, escalation timers) without code changes.

---

## Running Tests

```bash
# Unit tests only
mvn test

# Integration tests (requires Docker for Testcontainers)
mvn verify

# Single module
mvn test -pl talentflow-agent-sourcing
```

Integration tests use **Testcontainers** to spin up real PostgreSQL and Kafka instances automatically.

---

## Production Deployment

### Docker Compose (single host)

```bash
cp .env.example .env   # fill in production API keys
# Place google-credentials.json in a secure location
docker compose --profile app up -d
```

### Environment hardening for production

- Set `SPRING_PROFILES_ACTIVE=prod`
- Use strong, unique `DB_PASSWORD`
- Store API keys in a secrets manager (AWS Secrets Manager, HashiCorp Vault) rather than `.env`
- Mount `google-credentials.json` from a Docker secret or mounted volume with restricted permissions
- Enable TLS on the PostgreSQL connection (`sslmode=require` in `DB_URL`)

---

## Troubleshooting

| Symptom | Cause | Fix |
|---------|-------|-----|
| `docker compose up -d` hangs for 30+ min | App service triggered a Maven build inside Docker with empty cache | Use `docker compose up -d` (infra only) then run app locally, or see Docker build section above |
| `CreateProcess error=206` | Windows classpath too long when forking JVM | Use `java -jar` or `.\start-dev.ps1`; `mvn spring-boot:run` is pre-configured with `fork=false` |
| `no main manifest attribute` | Spring Boot `repackage` goal not bound | Run `mvn package` (not just `compile`) — the `repackage` execution is declared in `talentflow-app/pom.xml` |
| `io.jmix.bom:jmix-bom not found` | Wrong repository URL | Ensure `nexus.jmix.io/repository/public` is in your `pom.xml` repositories |
| App starts but Kafka connection refused | Kafka container not yet ready | Wait for `docker compose ps` to show Kafka as healthy, then restart the app |
| pgvector extension missing | PostgreSQL started without init script | Delete the `postgres_data` Docker volume and restart: `docker compose down -v && docker compose up -d` |

---

## License

This project is licensed under the MIT License.
