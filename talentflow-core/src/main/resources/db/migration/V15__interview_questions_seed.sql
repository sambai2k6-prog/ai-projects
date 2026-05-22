-- V15: Seed interview questions for a generic Software Engineer role
-- job_id IS NULL means these are template questions applicable to any software engineering position.
-- Agents can clone these questions and link them to a specific job_id at pipeline creation time.
-- Categories: TECHNICAL, BEHAVIORAL, TEAM_COLLABORATION, SITUATIONAL

INSERT INTO interview_question (id, job_id, question_text, category, order_index, is_active) VALUES

-- Technical questions
(uuid_generate_v4(), NULL,
 'Walk me through how you would design a horizontally scalable REST API that handles 10,000 requests per second. What components, patterns, and trade-offs would you consider?',
 'TECHNICAL', 1, TRUE),

(uuid_generate_v4(), NULL,
 'Explain the difference between optimistic and pessimistic locking in a relational database. When would you choose one over the other, and how would you implement each in Java?',
 'TECHNICAL', 2, TRUE),

(uuid_generate_v4(), NULL,
 'You are reviewing a pull request and you notice an N+1 query problem in a Spring Data JPA repository. How would you identify it, explain it to the author, and suggest a fix?',
 'TECHNICAL', 3, TRUE),

(uuid_generate_v4(), NULL,
 'Describe how event-driven architecture with Kafka differs from a traditional request/response model. What guarantees does Kafka provide, and what are the failure scenarios you must handle as a consumer?',
 'TECHNICAL', 4, TRUE),

-- Behavioral questions
(uuid_generate_v4(), NULL,
 'Describe a situation where you had to deliver a feature under significant time pressure while maintaining code quality. How did you prioritise, what trade-offs did you make, and what was the outcome?',
 'BEHAVIORAL', 5, TRUE),

(uuid_generate_v4(), NULL,
 'Tell me about a time you disagreed with a technical decision made by a more senior colleague or your team lead. How did you handle the disagreement, and what was the result?',
 'BEHAVIORAL', 6, TRUE),

-- Team collaboration questions
(uuid_generate_v4(), NULL,
 'Describe your approach to onboarding a new engineer into your team. What documentation, pairing practices, and mentorship activities do you find most effective, and why?',
 'TEAM_COLLABORATION', 7, TRUE),

-- Situational question
(uuid_generate_v4(), NULL,
 'A critical production service you own starts returning 500 errors for 20% of requests at 2 AM on a Saturday. Walk me step by step through how you would investigate, communicate, and resolve the incident.',
 'SITUATIONAL', 8, TRUE);
