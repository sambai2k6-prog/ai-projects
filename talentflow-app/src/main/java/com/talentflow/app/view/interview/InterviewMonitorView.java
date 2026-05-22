package com.talentflow.app.view.interview;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;

import java.util.UUID;

@Route("interview-monitor")
@ViewController("talentflow_InterviewMonitorView")
public class InterviewMonitorView extends StandardView {

    @ViewComponent
    private Span currentQuestion;

    @ViewComponent
    private Span timerDisplay;

    @ViewComponent
    private VerticalLayout transcriptContainer;

    @ViewComponent
    private Span sessionStatus;

    private UUID currentSessionId;
    private int elapsedSeconds = 0;

    @Subscribe
    public void onInit(InitEvent event) {
        currentQuestion.setText("Waiting for session to start...");
        timerDisplay.setText("00:00");
        sessionStatus.setText("IDLE");
        sessionStatus.getElement().setAttribute("theme", "badge");
    }

    /**
     * Called when a session is selected for monitoring.
     */
    public void monitorSession(UUID sessionId) {
        this.currentSessionId = sessionId;
        sessionStatus.setText("CONNECTING");
        sessionStatus.getElement().setAttribute("theme", "badge primary");
    }

    /**
     * Handle incoming interview event from WebSocket /topic/interview/{sessionId}.
     * Expected payload fields: type (QUESTION|TRANSCRIPT|STATUS), content, timeMs
     */
    public void handleInterviewEvent(InterviewEvent event) {
        getUI().ifPresent(ui -> ui.access(() -> {
            switch (event.type()) {
                case "QUESTION" -> {
                    currentQuestion.setText(event.content());
                    sessionStatus.setText("IN_PROGRESS");
                    sessionStatus.getElement().setAttribute("theme", "badge primary");
                }
                case "TRANSCRIPT" -> appendTranscript(event.content(), event.speaker());
                case "STATUS" -> {
                    sessionStatus.setText(event.content());
                    if ("COMPLETED".equals(event.content())) {
                        sessionStatus.getElement().setAttribute("theme", "badge success");
                    }
                }
                case "TIMER" -> timerDisplay.setText(formatTime(event.timeMs()));
                default -> { /* unknown event type */ }
            }
        }));
    }

    private void appendTranscript(String text, String speaker) {
        Div transcriptEntry = new Div();
        transcriptEntry.addClassName("transcript-entry");

        Span speakerLabel = new Span(speaker + ": ");
        speakerLabel.addClassName("transcript-speaker");
        speakerLabel.getElement().setAttribute("theme", "badge contrast");

        Span textSpan = new Span(text);
        textSpan.addClassName("transcript-text");

        transcriptEntry.add(speakerLabel, textSpan);
        transcriptContainer.add(transcriptEntry);
        transcriptContainer.getElement().executeJs("this.scrollTop = this.scrollHeight");
    }

    private String formatTime(long timeMs) {
        long totalSeconds = timeMs / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    public record InterviewEvent(String type, String content, String speaker, long timeMs) {}
}
