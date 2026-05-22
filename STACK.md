# STACK.md — Technology Stack & Maven Configuration

> **Load this file when:** writing or editing any `pom.xml`, adding dependencies,
> or checking version compatibility.

---

## TECHNOLOGY VERSIONS

| Technology | Version |
|------------|---------|
| Java | 21 (LTS, virtual threads) |
| JMIX | 2.3.x |
| Spring Boot | 3.2.x (via JMIX BOM) |
| Spring AI | 1.0.x |
| Spring Security | 6.x (via Spring Boot) |
| Maven | 3.9.x |
| PostgreSQL | 16 |
| pgvector | 0.7.x |
| Flyway | 10.x |
| Redis | 7.x |
| Apache Kafka | 3.7 |
| LangChain4j | 0.31.0 |
| Resilience4j | 2.x (via Spring Boot) |
| Flowable BPM | 7.x (via JMIX BPM) |
| Vaadin | 24.x (via JMIX) |
| Quartz | 2.3.x (via Spring Boot) |
| Testcontainers | 1.19.x |

---

## PARENT POM — `talentflow-ai/pom.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
           http://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>

  <groupId>com.talentflow</groupId>
  <artifactId>talentflow-ai</artifactId>
  <version>1.0.0-SNAPSHOT</version>
  <packaging>pom</packaging>
  <name>TalentFlow AI — Multi-Agent HR Platform</name>

  <modules>
    <module>talentflow-core</module>
    <module>talentflow-agent-sourcing</module>
    <module>talentflow-agent-shortlisting</module>
    <module>talentflow-agent-email</module>
    <module>talentflow-agent-interview</module>
    <module>talentflow-agent-feedback</module>
    <module>talentflow-orchestrator</module>
    <module>talentflow-app</module>
  </modules>

  <properties>
    <java.version>21</java.version>
    <maven.compiler.source>21</maven.compiler.source>
    <maven.compiler.target>21</maven.compiler.target>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>

    <!-- Core versions -->
    <jmix.version>2.3.1</jmix.version>
    <spring-ai.version>1.0.0</spring-ai.version>
    <langchain4j.version>0.31.0</langchain4j.version>
    <testcontainers.version>1.19.8</testcontainers.version>
    <google-api.version>2.2.0</google-api.version>
  </properties>

  <dependencyManagement>
    <dependencies>
      <!-- JMIX BOM (includes Spring Boot 3.2 BOM) -->
      <dependency>
        <groupId>io.jmix</groupId>
        <artifactId>jmix-bom</artifactId>
        <version>${jmix.version}</version>
        <type>pom</type>
        <scope>import</scope>
      </dependency>

      <!-- Spring AI BOM -->
      <dependency>
        <groupId>org.springframework.ai</groupId>
        <artifactId>spring-ai-bom</artifactId>
        <version>${spring-ai.version}</version>
        <type>pom</type>
        <scope>import</scope>
      </dependency>

      <!-- Testcontainers BOM -->
      <dependency>
        <groupId>org.testcontainers</groupId>
        <artifactId>testcontainers-bom</artifactId>
        <version>${testcontainers.version}</version>
        <type>pom</type>
        <scope>import</scope>
      </dependency>

      <!-- Internal modules -->
      <dependency>
        <groupId>com.talentflow</groupId>
        <artifactId>talentflow-core</artifactId>
        <version>${project.version}</version>
      </dependency>
    </dependencies>
  </dependencyManagement>

  <build>
    <pluginManagement>
      <plugins>
        <plugin>
          <groupId>org.springframework.boot</groupId>
          <artifactId>spring-boot-maven-plugin</artifactId>
          <configuration>
            <excludes>
              <exclude>
                <groupId>org.projectlombok</groupId>
                <artifactId>lombok</artifactId>
              </exclude>
            </excludes>
          </configuration>
        </plugin>
        <plugin>
          <groupId>org.flywaydb</groupId>
          <artifactId>flyway-maven-plugin</artifactId>
          <configuration>
            <url>${env.DB_URL}</url>
            <user>${env.DB_USER}</user>
            <password>${env.DB_PASSWORD}</password>
          </configuration>
        </plugin>
      </plugins>
    </pluginManagement>
  </build>

  <repositories>
    <repository>
      <id>jmix</id>
      <url>https://global.repo.jmix.io/repository/public</url>
    </repository>
    <repository>
      <id>spring-milestones</id>
      <url>https://repo.spring.io/milestone</url>
    </repository>
  </repositories>
</project>
```

---

## CORE MODULE POM — `talentflow-core/pom.xml`

```xml
<project>
  <parent>
    <groupId>com.talentflow</groupId>
    <artifactId>talentflow-ai</artifactId>
    <version>1.0.0-SNAPSHOT</version>
  </parent>
  <artifactId>talentflow-core</artifactId>
  <name>TalentFlow Core — Entities, DTOs, Events</name>

  <dependencies>
    <dependency><groupId>io.jmix.core</groupId><artifactId>jmix-core-starter</artifactId></dependency>
    <dependency><groupId>io.jmix.data</groupId><artifactId>jmix-eclipselink-starter</artifactId></dependency>
    <dependency><groupId>org.postgresql</groupId><artifactId>postgresql</artifactId><scope>runtime</scope></dependency>
    <dependency><groupId>org.flywaydb</groupId><artifactId>flyway-core</artifactId></dependency>
    <dependency><groupId>org.flywaydb</groupId><artifactId>flyway-database-postgresql</artifactId></dependency>
    <dependency><groupId>com.fasterxml.jackson.core</groupId><artifactId>jackson-databind</artifactId></dependency>
    <dependency><groupId>org.projectlombok</groupId><artifactId>lombok</artifactId><optional>true</optional></dependency>
  </dependencies>
</project>
```

---

## AGENT MODULE POM TEMPLATE

All five agent modules share this pom structure. Replace `{AGENT}` with:
`sourcing`, `shortlisting`, `email`, `interview`, `feedback`

```xml
<project>
  <parent>
    <groupId>com.talentflow</groupId>
    <artifactId>talentflow-ai</artifactId>
    <version>1.0.0-SNAPSHOT</version>
  </parent>
  <artifactId>talentflow-agent-{AGENT}</artifactId>

  <dependencies>
    <!-- Internal core -->
    <dependency>
      <groupId>com.talentflow</groupId>
      <artifactId>talentflow-core</artifactId>
    </dependency>

    <!-- Spring AI — Anthropic Claude -->
    <dependency>
      <groupId>org.springframework.ai</groupId>
      <artifactId>spring-ai-anthropic-spring-boot-starter</artifactId>
    </dependency>

    <!-- Spring AI — OpenAI embeddings -->
    <dependency>
      <groupId>org.springframework.ai</groupId>
      <artifactId>spring-ai-openai-spring-boot-starter</artifactId>
    </dependency>

    <!-- Spring AI — pgvector store -->
    <dependency>
      <groupId>org.springframework.ai</groupId>
      <artifactId>spring-ai-pgvector-store-spring-boot-starter</artifactId>
    </dependency>

    <!-- Kafka -->
    <dependency>
      <groupId>org.springframework.kafka</groupId>
      <artifactId>spring-kafka</artifactId>
    </dependency>

    <!-- Redis -->
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-data-redis</artifactId>
    </dependency>

    <!-- Resilience4j -->
    <dependency>
      <groupId>io.github.resilience4j</groupId>
      <artifactId>resilience4j-spring-boot3</artifactId>
    </dependency>

    <!-- LangChain4j -->
    <dependency>
      <groupId>dev.langchain4j</groupId>
      <artifactId>langchain4j-spring-boot-starter</artifactId>
      <version>${langchain4j.version}</version>
    </dependency>

    <!-- Testing -->
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-test</artifactId>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>org.testcontainers</groupId>
      <artifactId>postgresql</artifactId>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>org.testcontainers</groupId>
      <artifactId>kafka</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>
</project>
```

---

## APP MODULE POM — `talentflow-app/pom.xml`

```xml
<project>
  <parent>
    <groupId>com.talentflow</groupId>
    <artifactId>talentflow-ai</artifactId>
    <version>1.0.0-SNAPSHOT</version>
  </parent>
  <artifactId>talentflow-app</artifactId>

  <dependencies>
    <!-- All agent modules -->
    <dependency><groupId>com.talentflow</groupId><artifactId>talentflow-orchestrator</artifactId></dependency>

    <!-- JMIX add-ons -->
    <dependency><groupId>io.jmix.ui</groupId><artifactId>jmix-flowui-starter</artifactId></dependency>
    <dependency><groupId>io.jmix.security</groupId><artifactId>jmix-security-starter</artifactId></dependency>
    <dependency><groupId>io.jmix.security</groupId><artifactId>jmix-security-flowui-starter</artifactId></dependency>
    <dependency><groupId>io.jmix.audit</groupId><artifactId>jmix-audit-starter</artifactId></dependency>
    <dependency><groupId>io.jmix.reports</groupId><artifactId>jmix-reports-starter</artifactId></dependency>
    <dependency><groupId>io.jmix.bpm</groupId><artifactId>jmix-bpm-starter</artifactId></dependency>
    <dependency><groupId>io.jmix.email</groupId><artifactId>jmix-email-starter</artifactId></dependency>
    <dependency><groupId>io.jmix.rest</groupId><artifactId>jmix-rest-starter</artifactId></dependency>
    <dependency><groupId>io.jmix.charts</groupId><artifactId>jmix-charts-starter</artifactId></dependency>

    <!-- Google APIs -->
    <dependency>
      <groupId>com.google.api-client</groupId>
      <artifactId>google-api-client</artifactId>
      <version>${google-api.version}</version>
    </dependency>
    <dependency>
      <groupId>com.google.apis</groupId>
      <artifactId>google-api-services-calendar</artifactId>
      <version>v3-rev20231123-2.0.0</version>
    </dependency>
    <dependency>
      <groupId>com.google.apis</groupId>
      <artifactId>google-api-services-gmail</artifactId>
      <version>v1-rev20231030-2.0.0</version>
    </dependency>
    <dependency>
      <groupId>com.google.auth</groupId>
      <artifactId>google-auth-library-oauth2-http</artifactId>
      <version>1.23.0</version>
    </dependency>

    <!-- Quartz -->
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-quartz</artifactId>
    </dependency>

    <!-- WebSocket -->
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-websocket</artifactId>
    </dependency>

    <!-- SpringDoc OpenAPI -->
    <dependency>
      <groupId>org.springdoc</groupId>
      <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
      <version>2.5.0</version>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-maven-plugin</artifactId>
      </plugin>
    </plugins>
  </build>
</project>
```
