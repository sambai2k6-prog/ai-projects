# CLAUDE.md — TalentFlow AI: Multi-Agent HR Recruitment Platform

> **Claude Code instructions:** Read this file first on every session. It contains
> pointers to all context files. Load only the file(s) relevant to the task at hand
> to minimise token usage. Never re-read a file you already loaded in the same session.

---

## 1. PROJECT IDENTITY

| Key | Value |
|-----|-------|
| **App name** | TalentFlow AI |
| **Purpose** | End-to-end AI-powered recruitment pipeline |
| **Version** | 1.0.0-SNAPSHOT |
| **Java** | 21 (virtual threads enabled) |
| **Framework** | JMIX 2.3.x (Spring Boot 3.2.x embedded) |
| **Build** | Maven 3.9.x |
| **DB** | PostgreSQL 16 + pgvector extension |
| **LLM** | Anthropic Claude claude-sonnet-4-20250514 via Spring AI |
| **Root package** | `com.talentflow` |
| **Artifact group** | `com.talentflow` |

---

## 2. CONTEXT FILE MAP — load only what you need

| File | Load when working on… |
|------|-----------------------|
| `docs/STACK.md` | Dependencies, versions, Maven BOM imports |
| `docs/SCHEMA.md` | Database tables, columns, indexes, Flyway scripts |
| `docs/ENTITIES.md` | JPA entity classes, JMIX annotations, relationships |
| `docs/ARCHITECTURE.md` | Module layout, Kafka topics, agent pipeline flow |
| `agents/AGENT_SOURCING.md` | Agent 1 — candidate sourcing implementation |
| `agents/AGENT_SHORTLISTING.md` | Agent 2 — shortlisting + pgvector scoring |
| `agents/AGENT_EMAIL.md` | Agent 3 — email, calendar, video room scheduling |
| `agents/AGENT_INTERVIEW.md` | Agent 4 — live AI video interview conductor |
| `agents/AGENT_FEEDBACK.md` | Agent 5 — transcript scoring + report generation |
| `modules/ORCHESTRATOR.md` | Pipeline state machine, Kafka listeners, BPM |
| `modules/SECURITY.md` | JMIX roles, Spring Security, OAuth2 |
| `modules/UI_SCREENS.md` | All JMIX Vaadin screen specs |
| `modules/TESTING.md` | Testcontainers, integration test patterns |
| `modules/DEVOPS.md` | Maven config, Docker Compose, env vars |

---

## 3. FIVE-AGENT PIPELINE (summary)

```
[JD Input] ──► Agent1:Sourcing ──► Agent2:Shortlisting ──► Agent3:Email
                    │                      │                      │
               Kafka event            Kafka event           Kafka event
                    ▼                      ▼                      ▼
              20 candidates           Top 5 ranked         3 invitations sent
                                                                   │
                                                           [Quartz trigger]
                                                                   ▼
                                                       Agent4:Interview (live)
                                                                   │
                                                           Kafka event
                                                                   ▼
                                                       Agent5:Feedback (report)
```

Agents communicate **only via Kafka**. Never call agent methods directly.

---

## 4. MANDATORY CODING RULES (apply to every file generated)

1. All agent classes → `@Service` Spring beans, never static helpers
2. All Claude calls → `chatClient.call().entity(MyRecord.class)` structured output
3. DTOs from Claude → Java `record` types annotated with `@JsonProperty`
4. DB writes in agents → `@Transactional`; audit log writes → `REQUIRES_NEW`
5. Inter-agent comms → Kafka only (topics listed in `docs/ARCHITECTURE.md`)
6. External API calls → `@Retryable` + `@CircuitBreaker` (Resilience4j)
7. Parallel searches → `Executors.newVirtualThreadPerTaskExecutor()` (Java 21)
8. Every agent action → write `AgentAuditLog` via `@Around` AOP
9. JMIX UI → lazy loading via `CollectionContainer` + `DataLoadCoordinator`
10. Secrets → env vars only, never hardcoded
11. All REST endpoints → OpenAPI 3.0 via SpringDoc

---

## 5. KEY PACKAGE CONVENTIONS

```
com.talentflow.core.*          → shared entities, events, repos, DTOs
com.talentflow.agent.sourcing  → Agent 1
com.talentflow.agent.shortlist → Agent 2
com.talentflow.agent.email     → Agent 3
com.talentflow.agent.interview → Agent 4
com.talentflow.agent.feedback  → Agent 5
com.talentflow.orchestrator.*  → pipeline coordinator + BPM
com.talentflow.app.*           → JMIX UI screens, security, reports
```

---

## 6. QUICK REFERENCE — KAFKA TOPICS

| Topic | Producer | Consumer |
|-------|----------|----------|
| `talent.candidates.sourced` | Agent 1 | Orchestrator → Agent 2 |
| `talent.candidates.shortlisted` | Agent 2 | Orchestrator → Agent 3 |
| `talent.interviews.scheduled` | Agent 3 | Orchestrator (Quartz setup) |
| `talent.interview.completed` | Agent 4 | Agent 5 + Orchestrator |
| `talent.feedback.ready` | Agent 5 | Orchestrator → Notify recruiter |

---

## 7. MAVEN MODULE LAYOUT (summary)

```
talentflow-ai/                     ← parent pom.xml
├── talentflow-core/               ← entities, DTOs, events, repos
├── talentflow-agent-sourcing/
├── talentflow-agent-shortlisting/
├── talentflow-agent-email/
├── talentflow-agent-interview/
├── talentflow-agent-feedback/
├── talentflow-orchestrator/
└── talentflow-app/                ← JMIX UI + main Spring Boot app
```

Full Maven pom.xml specs → `docs/STACK.md`
Full module layout → `docs/ARCHITECTURE.md`

---

## 8. HOW TO USE THESE FILES WITH CLAUDE CODE

```bash
# Start a new Claude Code session for a specific agent:
# 1. Claude Code will auto-read CLAUDE.md (this file)
# 2. Then ask it to read only the relevant context file, e.g.:

"Read agents/AGENT_SOURCING.md then implement the SourcingAgent class"
"Read docs/SCHEMA.md then generate all Flyway migration scripts"
"Read docs/ENTITIES.md and agents/AGENT_FEEDBACK.md then build FeedbackAgent"
```

**Do NOT** ask Claude Code to read all files at once — load per-task only.
