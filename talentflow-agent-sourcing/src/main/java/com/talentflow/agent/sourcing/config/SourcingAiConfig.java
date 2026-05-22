package com.talentflow.agent.sourcing.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SourcingAiConfig {

    @Bean
    public ChatClient sourcingChatClient(ChatClient.Builder builder) {
        return builder
                .defaultSystem("""
                        You are a senior technical recruiter with deep knowledge of software
                        engineering roles. Extract structured data and score candidates accurately.
                        Always return valid JSON exactly matching the requested schema.
                        Never include markdown fences or explanatory text outside the JSON.
                        """)
                .build();
    }
}
