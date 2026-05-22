package com.talentflow.app.view.pipeline;

import com.talentflow.core.entity.PipelineRun;
import com.talentflow.core.repository.PipelineRunRepository;
import com.talentflow.orchestrator.RecruitmentPipelineOrchestrator;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.UUID;

@Route("pipeline-dashboard")
@ViewController("talentflow_PipelineDashboardView")
public class PipelineDashboardView extends StandardView {

    @Autowired
    private PipelineRunRepository pipelineRunRepository;

    @ViewComponent
    private Span sourcingStatus;

    @ViewComponent
    private Span shortlistingStatus;

    @ViewComponent
    private Span schedulingStatus;

    @ViewComponent
    private Span interviewingStatus;

    @ViewComponent
    private Span feedbackStatus;

    @ViewComponent
    private Span completeStatus;

    private UUID currentJobId;

    @Subscribe
    public void onInit(InitEvent event) {
        // Initialize all status spans with default state
        updateStatusSpan(sourcingStatus, "PENDING");
        updateStatusSpan(shortlistingStatus, "PENDING");
        updateStatusSpan(schedulingStatus, "PENDING");
        updateStatusSpan(interviewingStatus, "PENDING");
        updateStatusSpan(feedbackStatus, "PENDING");
        updateStatusSpan(completeStatus, "PENDING");
    }

    /**
     * Called from the UI when a job is selected for monitoring.
     * Loads the latest pipeline run and subscribes to WebSocket updates.
     */
    public void monitorJob(UUID jobId) {
        this.currentJobId = jobId;
        pipelineRunRepository.findTopByJobIdOrderByStartedAtDesc(jobId)
                .ifPresent(this::applyPipelineState);
    }

    private void applyPipelineState(PipelineRun run) {
        String stage = run.getCurrentStage();
        String status = run.getStageStatus();
        updateStageDisplay(stage, status);
    }

    /**
     * Handle incoming WebSocket pipeline stage event.
     * This method is called by the WebSocket subscription handler.
     */
    public void handleStageEvent(RecruitmentPipelineOrchestrator.PipelineStageEvent stageEvent) {
        getUI().ifPresent(ui -> ui.access(() ->
                updateStageDisplay(stageEvent.stage(), stageEvent.status())
        ));
    }

    private void updateStageDisplay(String stage, String status) {
        switch (stage) {
            case "SOURCING" -> updateStatusSpan(sourcingStatus, status);
            case "SHORTLISTING" -> updateStatusSpan(shortlistingStatus, status);
            case "SCHEDULING" -> updateStatusSpan(schedulingStatus, status);
            case "INTERVIEWING" -> updateStatusSpan(interviewingStatus, status);
            case "FEEDBACK" -> updateStatusSpan(feedbackStatus, status);
            case "COMPLETE" -> {
                updateStatusSpan(completeStatus, status);
                markAllCompleted();
            }
            default -> { /* unknown stage, ignore */ }
        }
    }

    private void updateStatusSpan(Span span, String status) {
        span.setText(status);
        span.getElement().getThemeList().clear();
        switch (status) {
            case "IN_PROGRESS" -> span.getElement().setAttribute("theme", "badge primary");
            case "COMPLETED", "SUCCESS" -> span.getElement().setAttribute("theme", "badge success");
            case "FAILED", "ERROR" -> span.getElement().setAttribute("theme", "badge error");
            case "WAITING_RECRUITER", "WAITING_SCHEDULED_TIME" ->
                    span.getElement().setAttribute("theme", "badge contrast");
            default -> span.getElement().setAttribute("theme", "badge");
        }
    }

    private void markAllCompleted() {
        updateStatusSpan(sourcingStatus, "COMPLETED");
        updateStatusSpan(shortlistingStatus, "COMPLETED");
        updateStatusSpan(schedulingStatus, "COMPLETED");
        updateStatusSpan(interviewingStatus, "COMPLETED");
        updateStatusSpan(feedbackStatus, "COMPLETED");
    }
}
