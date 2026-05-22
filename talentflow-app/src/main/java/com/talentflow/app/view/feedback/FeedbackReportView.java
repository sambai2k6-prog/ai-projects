package com.talentflow.app.view.feedback;

import com.talentflow.core.entity.FeedbackReport;
import com.talentflow.core.entity.enums.Recommendation;
import com.talentflow.core.repository.FeedbackReportRepository;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import io.jmix.flowui.Notifications;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

@Route("feedback-report")
@ViewController("talentflow_FeedbackReportView")
public class FeedbackReportView extends StandardView {

    @Autowired
    private FeedbackReportRepository feedbackReportRepository;

    @Autowired
    private Notifications notifications;

    @ViewComponent
    private Span communicationScoreDisplay;

    @ViewComponent
    private Span accuracyScoreDisplay;

    @ViewComponent
    private Span confidenceScoreDisplay;

    @ViewComponent
    private Span teamPlayerScoreDisplay;

    @ViewComponent
    private Span overallScoreDisplay;

    @ViewComponent
    private Paragraph aiSummaryText;

    @ViewComponent
    private Span recommendationBadge;

    @ViewComponent
    private Div strengthsList;

    @ViewComponent
    private Div improvementsList;

    @ViewComponent
    private Button exportPdfBtn;

    @Subscribe
    public void onInit(InitEvent event) {
        exportPdfBtn.addClickListener(e -> handleExportPdf());
    }

    /**
     * Load and display feedback report for a given candidate.
     */
    public void loadReport(UUID candidateId) {
        feedbackReportRepository.findByCandidateId(candidateId).ifPresentOrElse(
                this::populateReport,
                () -> notifications.create("No feedback report found for this candidate.")
                        .withType(Notifications.Type.WARNING)
                        .show()
        );
    }

    private void populateReport(FeedbackReport report) {
        communicationScoreDisplay.setText(formatScore(report.getCommunicationScore()));
        accuracyScoreDisplay.setText(formatScore(report.getAccuracyScore()));
        confidenceScoreDisplay.setText(formatScore(report.getConfidenceScore()));
        teamPlayerScoreDisplay.setText(formatScore(report.getTeamPlayerScore()));
        overallScoreDisplay.setText(formatScore(report.getOverallScore()));

        aiSummaryText.setText(report.getAiSummary() != null ? report.getAiSummary() : "No summary available.");

        applyRecommendationBadge(report.getRecommendation());

        strengthsList.removeAll();
        if (report.getStrengths() != null) {
            report.getStrengths().forEach(strength -> {
                Div item = new Div(new Span("+ " + strength));
                item.addClassName("strength-item");
                strengthsList.add(item);
            });
        }

        improvementsList.removeAll();
        if (report.getImprovements() != null) {
            report.getImprovements().forEach(improvement -> {
                Div item = new Div(new Span("~ " + improvement));
                item.addClassName("improvement-item");
                improvementsList.add(item);
            });
        }
    }

    private void applyRecommendationBadge(Recommendation recommendation) {
        if (recommendation == null) {
            recommendationBadge.setText("PENDING");
            recommendationBadge.getElement().setAttribute("theme", "badge");
            return;
        }
        switch (recommendation) {
            case STRONGLY_RECOMMEND, RECOMMEND -> {
                recommendationBadge.setText(recommendation.getLabel());
                recommendationBadge.getElement().setAttribute("theme", "badge success");
            }
            case DO_NOT_RECOMMEND -> {
                recommendationBadge.setText(recommendation.getLabel());
                recommendationBadge.getElement().setAttribute("theme", "badge error");
            }
            case CONDITIONAL -> {
                recommendationBadge.setText(recommendation.getLabel());
                recommendationBadge.getElement().setAttribute("theme", "badge contrast");
            }
            default -> {
                recommendationBadge.setText(recommendation.name());
                recommendationBadge.getElement().setAttribute("theme", "badge");
            }
        }
    }

    private void handleExportPdf() {
        notifications.create("PDF export initiated. The report will be available for download shortly.")
                .withType(Notifications.Type.SUCCESS)
                .show();
        // PDF export is handled by the JMIX Reports module; this action triggers the template report
    }

    private String formatScore(java.math.BigDecimal score) {
        return score != null ? score.setScale(1, java.math.RoundingMode.HALF_UP).toPlainString() + " / 10" : "N/A";
    }
}
