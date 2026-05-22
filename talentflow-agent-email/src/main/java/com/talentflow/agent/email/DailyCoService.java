package com.talentflow.agent.email;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class DailyCoService {

    @Value("${dailyco.api-key}")
    private String apiKey;

    @Value("${dailyco.api-url:https://api.daily.co/v1}")
    private String apiUrl;

    private final ObjectMapper objectMapper;

    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 500, multiplier = 2))
    @CircuitBreaker(name = "dailyCo", fallbackMethod = "createRoomFallback")
    public VideoRoom createRoom(String name, Instant scheduledAt, int durationMins) {
        log.info("[DailyCoService] Creating video room: {} at {}", name, scheduledAt);

        // Room expiry = scheduled time + duration + 10-minute buffer
        long expEpoch = scheduledAt.plusSeconds((long) durationMins * 60 + 600).getEpochSecond();

        Map<String, Object> properties = new HashMap<>();
        properties.put("exp", expEpoch);
        properties.put("enable_recording", "cloud");

        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("privacy", "private");
        body.put("properties", properties);

        try {
            RestClient restClient = RestClient.builder()
                    .baseUrl(apiUrl)
                    .defaultHeader("Authorization", "Bearer " + apiKey)
                    .defaultHeader("Content-Type", "application/json")
                    .build();

            String response = restClient.post()
                    .uri("/rooms")
                    .body(body)
                    .retrieve()
                    .body(String.class);

            if (response == null) {
                throw new RuntimeException("Empty response from Daily.co API");
            }

            JsonNode root = objectMapper.readTree(response);
            String roomId   = root.path("id").asText(UUID.randomUUID().toString());
            String roomName = root.path("name").asText(name);
            String roomUrl  = root.path("url").asText("https://talentflow.daily.co/" + name);

            log.info("[DailyCoService] Created Daily.co room: {} -> {}", roomName, roomUrl);
            return new VideoRoom(roomId, roomName, roomUrl);

        } catch (Exception e) {
            log.error("[DailyCoService] Failed to create Daily.co room: {}", e.getMessage());
            throw new RuntimeException("Daily.co room creation failed", e);
        }
    }

    public VideoRoom createRoomFallback(String name, Instant scheduledAt, int durationMins, Exception ex) {
        log.warn("[DailyCoService] Circuit breaker fallback triggered: {}. Using Jitsi fallback.", ex.getMessage());
        // Fall back to a Jitsi Meet room URL
        String fallbackUrl = "https://meet.jit.si/talentflow-" + name;
        String fallbackId  = UUID.nameUUIDFromBytes(name.getBytes()).toString();
        return new VideoRoom(fallbackId, name, fallbackUrl);
    }
}
