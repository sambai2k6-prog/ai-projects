package com.talentflow.orchestrator.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic candidatesSourced() {
        return TopicBuilder.name("talent.candidates.sourced").partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic candidatesShortlisted() {
        return TopicBuilder.name("talent.candidates.shortlisted").partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic interviewsScheduled() {
        return TopicBuilder.name("talent.interviews.scheduled").partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic interviewCompleted() {
        return TopicBuilder.name("talent.interview.completed").partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic feedbackReady() {
        return TopicBuilder.name("talent.feedback.ready").partitions(3).replicas(1).build();
    }
}
