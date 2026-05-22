package com.talentflow.agent.feedback;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FeedbackAiConfig {

    @Bean
    public ChatClient feedbackChatClient(ChatClient.Builder builder) {
        return builder.defaultSystem("""
                You are a senior HR evaluation expert with 15 years of experience.
                Analyse interview transcripts objectively and provide evidence-based assessments.
                Always return valid JSON exactly matching the requested schema.
                """).build();
    }
}
