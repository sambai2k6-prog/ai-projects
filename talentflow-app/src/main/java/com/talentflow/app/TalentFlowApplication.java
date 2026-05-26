package com.talentflow.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Main Spring Boot entry point.
 *
 * <p>{@code @EnableJpaRepositories} is declared explicitly because JMIX's EclipseLink
 * auto-configuration creates {@code EntityManagerFactory} directly (not via
 * {@code LocalContainerEntityManagerFactoryBean}), which causes Spring Boot's
 * {@code JpaRepositoriesAutoConfiguration} to back off.  The explicit declaration
 * bypasses that conditional check and wires all Spring Data JPA repositories in
 * {@code com.talentflow.core.repository} to JMIX's {@code entityManagerFactory} bean.
 */
@SpringBootApplication(scanBasePackages = "com.talentflow")
@EnableJpaRepositories(basePackages = "com.talentflow.core.repository")
public class TalentFlowApplication {

    public static void main(String[] args) {
        SpringApplication.run(TalentFlowApplication.class, args);
    }
}
