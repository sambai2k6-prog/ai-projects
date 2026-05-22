# UI_SCREENS.md — JMIX Vaadin UI Screens

> **Load this file when:** creating or editing JMIX UI screens, XML view descriptors,
> or Vaadin components. Package: `com.talentflow.app.screen`

---

## SCREEN 1 — Job Description List View

```java
@Route(value = "job-descriptions", layout = MainLayout.class)
@ViewController("talentflow_JobDescriptionListView")
@ViewDescriptor("job-description-list-view.xml")
@LookupComponent("jobDescriptionsDataGrid")
@DialogMode(width = "64em")
public class JobDescriptionListView extends StandardListView<JobDescription> {

    @Autowired private RecruitmentPipelineOrchestrator orchestrator;
    @Autowired private Notifications notifications;

    @Subscribe("startPipelineBtn")
    public void onStartPipeline(ActionPerformedEvent event) {
        JobDescription selected = jobDescriptionsDataGrid.getSingleSelectedItem();
        if (selected == null) { notifications.show("Select a job first"); return; }
        orchestrator.startPipeline(selected.getId());
        notifications.show("Pipeline started for: " + selected.getTitle());
    }
}
```

XML descriptor columns: title, status (badge renderer), createdDate, action buttons.

---

## SCREEN 2 — Pipeline Dashboard View

```java
@Route(value = "pipeline/:jobId", layout = MainLayout.class)
@ViewController("talentflow_PipelineDashboardView")
@ViewDescriptor("pipeline-dashboard-view.xml")
public class PipelineDashboardView extends StandardView {

    @ViewComponent private Span sourcingStatus;
    @ViewComponent private Span shortlistingStatus;
    @ViewComponent private Span schedulingStatus;
    @ViewComponent private Span interviewingStatus;
    @ViewComponent private Span feedbackStatus;
    @ViewComponent private DataGrid<Candidate> candidatesGrid;

    // WebSocket subscription: /topic/pipeline/{jobId}
    // On each PipelineStageEvent, update the appropriate Span status badge

    @Subscribe
    public void onInit(InitEvent event) {
        // Load jobId from URL parameter, subscribe to WebSocket
    }
}
```

---

## SCREEN 3 — Candidate List View

```java
@Route(value = "candidates", layout = MainLayout.class)
@ViewController("talentflow_CandidateListView")
@ViewDescriptor("candidate-list-view.xml")
@LookupComponent("candidatesDataGrid")
public class CandidateListView extends StandardListView<Candidate> {
    // Columns: fullName, currentRole, yearsExp, matchScore (ProgressBar renderer),
    //          sourcePlatform, shortlisted (badge)
    // Filter: by job, by source platform, by match score range
    // Actions: View Profile, View Feedback, Export to Excel (JMIX Reports)
}
```

---

## SCREEN 4 — Interview Monitor View

```java
@Route(value = "interview-monitor/:sessionId", layout = MainLayout.class)
@ViewController("talentflow_InterviewMonitorView")
@ViewDescriptor("interview-monitor-view.xml")
public class InterviewMonitorView extends StandardView {
    // Left panel: candidate info + interview schedule details
    // Center: current question display (large text) + timer
    // Right: live transcript feed (auto-scrolling VirtualList)
    // Bottom: recording status indicator (red dot animation when active)
    // WebSocket: subscribe to /topic/interview/{sessionId}
    // On SessionEvent type=QUESTION → update question panel
    // On SessionEvent type=COMPLETED → show completion banner
}
```

---

## SCREEN 5 — Feedback Report View

```java
@Route(value = "feedback/:reportId", layout = MainLayout.class)
@ViewController("talentflow_FeedbackReportView")
@ViewDescriptor("feedback-report-view.xml")
public class FeedbackReportView extends StandardView {

    @Autowired private JmixReportService reportService;

    // Layout:
    // Top: candidate name, role, overall score (large number)
    // Middle-left: 4 metric cards (communication/accuracy/confidence/teamPlayer)
    //              Each card: label + score number + coloured progress bar
    // Middle-right: JMIX Chart (radar/spider chart with 4 axes)
    // Bottom: AI summary paragraph (read-only TextArea)
    // Bottom: Recommendation badge (colour-coded by enum value)
    // Actions: Export PDF (triggers JMIX Reports), Back to List

    @Subscribe("exportPdfBtn")
    public void onExportPdf(ActionPerformedEvent event) {
        // Trigger JMIX Report download for current report
    }
}
```
