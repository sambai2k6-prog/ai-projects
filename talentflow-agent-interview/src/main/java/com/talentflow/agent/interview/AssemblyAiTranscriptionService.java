package com.talentflow.agent.interview;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class AssemblyAiTranscriptionService {

    @Value("${assemblyai.api-key}")
    private String apiKey;

    @Value("${assemblyai.realtime-url:wss://api.assemblyai.com/v2/realtime/ws}")
    private String realtimeUrl;

    private final ConcurrentHashMap<UUID, BlockingQueue<String>> answerQueues = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, WebSocketSession> wsSessions = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Opens a WebSocket connection to AssemblyAI real-time transcription
     * and begins buffering FinalTranscript segments for the given session.
     *
     * @param sessionId   unique interview session ID
     * @param videoRoomId Daily.co room ID (unused in server-side connection; audio is streamed by the browser)
     */
    public void startSession(UUID sessionId, String videoRoomId) {
        log.info("[AssemblyAI] Starting transcription session {} for room {}", sessionId, videoRoomId);

        BlockingQueue<String> queue = new LinkedBlockingQueue<>();
        answerQueues.put(sessionId, queue);

        StandardWebSocketClient wsClient = new StandardWebSocketClient();

        WebSocketHandler handler = new WebSocketHandler() {
            @Override
            public void afterConnectionEstablished(WebSocketSession session) throws Exception {
                log.info("[AssemblyAI] WebSocket connection established for session {}", sessionId);
                wsSessions.put(sessionId, session);

                // Authenticate with AssemblyAI
                String authMsg = "{\"token\": \"" + apiKey + "\"}";
                session.sendMessage(new TextMessage(authMsg));
            }

            @Override
            public void handleMessage(WebSocketSession session, WebSocketMessage<?> message) {
                try {
                    String payload = message.getPayload().toString();
                    JsonNode node = objectMapper.readTree(payload);

                    String messageType = node.path("message_type").asText("");
                    if ("FinalTranscript".equals(messageType)) {
                        String text = node.path("text").asText("").trim();
                        if (!text.isBlank()) {
                            log.debug("[AssemblyAI] FinalTranscript for session {}: {}", sessionId, text);
                            queue.offer(text);
                        }
                    }
                } catch (Exception e) {
                    log.error("[AssemblyAI] Error parsing WebSocket message: {}", e.getMessage());
                }
            }

            @Override
            public void handleTransportError(WebSocketSession session, Throwable exception) {
                log.error("[AssemblyAI] WebSocket transport error for session {}: {}",
                        sessionId, exception.getMessage());
            }

            @Override
            public void afterConnectionClosed(WebSocketSession session, CloseStatus closeStatus) {
                log.info("[AssemblyAI] WebSocket closed for session {} (status={})", sessionId, closeStatus);
                wsSessions.remove(sessionId);
            }

            @Override
            public boolean supportsPartialMessages() {
                return false;
            }
        };

        try {
            // sample_rate=16000 required by AssemblyAI real-time API
            URI uri = URI.create(realtimeUrl + "?sample_rate=16000");
            wsClient.execute(handler, null, uri);
        } catch (Exception e) {
            log.error("[AssemblyAI] Failed to connect to AssemblyAI WebSocket for session {}: {}",
                    sessionId, e.getMessage());
            // Continue without transcription — answers will be "[No response captured]"
        }
    }

    /**
     * Waits for the candidate's answer by draining the transcript queue.
     * A gap of 3 seconds with no new segments is treated as end-of-answer.
     *
     * @param sessionId      the interview session
     * @param timeoutSeconds maximum total wait time
     * @return the full concatenated answer, or {@code null} on interrupt
     */
    public String waitForAnswer(UUID sessionId, int timeoutSeconds) {
        BlockingQueue<String> queue = answerQueues.get(sessionId);
        if (queue == null) {
            log.warn("[AssemblyAI] No queue found for session {} — returning empty answer", sessionId);
            return "";
        }

        StringBuilder answer = new StringBuilder();
        long deadline = System.currentTimeMillis() + ((long) timeoutSeconds * 1000L);

        try {
            while (System.currentTimeMillis() < deadline) {
                // 3-second silence = end of answer
                String segment = queue.poll(3, TimeUnit.SECONDS);
                if (segment == null) {
                    break; // silence detected
                }
                if (!answer.isEmpty()) {
                    answer.append(" ");
                }
                answer.append(segment);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[AssemblyAI] waitForAnswer interrupted for session {}", sessionId);
            return null;
        }

        String result = answer.toString().trim();
        log.debug("[AssemblyAI] Answer collected for session {} ({} chars)", sessionId, result.length());
        return result;
    }

    /**
     * Closes the WebSocket connection and cleans up state for the given session.
     */
    public void stopSession(UUID sessionId) {
        log.info("[AssemblyAI] Stopping transcription session {}", sessionId);

        WebSocketSession ws = wsSessions.remove(sessionId);
        if (ws != null && ws.isOpen()) {
            try {
                ws.close(CloseStatus.NORMAL);
            } catch (Exception e) {
                log.warn("[AssemblyAI] Error closing WebSocket for session {}: {}", sessionId, e.getMessage());
            }
        }

        answerQueues.remove(sessionId);
        log.info("[AssemblyAI] Transcription session {} stopped", sessionId);
    }
}
