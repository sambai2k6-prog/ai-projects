-- V16: Insert a sample JobDescription for a Senior Java Backend Engineer position.
-- This record is used for local development, demo environments, and integration tests.
-- Status is set to ACTIVE so the sourcing agent can pick it up immediately.

INSERT INTO job_description (
    id,
    version,
    title,
    description,
    keywords,
    required_skills,
    experience_min,
    status,
    created_by,
    created_date,
    last_modified_by,
    last_modified_date,
    deleted_by,
    delete_ts
) VALUES (
    uuid_generate_v4(),
    0,
    'Senior Java Backend Engineer',
    E'We are looking for a Senior Java Backend Engineer to join our growing platform team. '
    'In this role you will design and build high-throughput, low-latency microservices that '
    'power our AI-driven HR automation platform. You will work closely with ML engineers, '
    'product managers, and frontend engineers to deliver features end-to-end.\n\n'
    '**Responsibilities:**\n'
    '- Architect and implement scalable Java 21 microservices using Spring Boot 3.x\n'
    '- Design PostgreSQL schemas, write efficient JPQL/native queries, and manage Flyway migrations\n'
    '- Integrate with Kafka for event-driven inter-service communication\n'
    '- Participate in on-call rotation and drive incident resolution\n'
    '- Mentor junior engineers and lead technical design reviews\n'
    '- Contribute to CI/CD pipeline improvements and infrastructure-as-code practices\n\n'
    '**Requirements:**\n'
    '- 5+ years of Java backend development experience\n'
    '- Deep expertise in Spring Boot, Spring Data JPA, and Spring Security\n'
    '- Strong understanding of relational databases (PostgreSQL preferred)\n'
    '- Experience with message brokers (Kafka or RabbitMQ)\n'
    '- Familiarity with Docker, Kubernetes, and cloud platforms (AWS/GCP/Azure)\n'
    '- Excellent communication skills and ability to work in an agile environment\n\n'
    '**Nice to have:**\n'
    '- Experience with pgvector or other vector database extensions\n'
    '- Knowledge of AI/ML integration patterns and LLM APIs\n'
    '- Contributions to open-source projects',
    ARRAY['java', 'spring-boot', 'microservices', 'postgresql', 'kafka', 'kubernetes', 'docker', 'rest-api', 'backend', 'senior'],
    ARRAY['Java 21', 'Spring Boot 3.x', 'Spring Data JPA', 'PostgreSQL', 'Apache Kafka', 'Docker', 'Kubernetes', 'REST API design', 'Flyway', 'Git'],
    5,
    'ACTIVE',
    'system',
    NOW(),
    'system',
    NOW(),
    NULL,
    NULL
);
