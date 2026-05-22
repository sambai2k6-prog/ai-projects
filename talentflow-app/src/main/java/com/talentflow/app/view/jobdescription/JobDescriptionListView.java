package com.talentflow.app.view.jobdescription;

import com.talentflow.core.entity.JobDescription;
import com.talentflow.orchestrator.RecruitmentPipelineOrchestrator;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import com.vaadin.flow.component.button.Button;
import org.springframework.beans.factory.annotation.Autowired;

@Route("job-descriptions")
@ViewController("talentflow_JobDescriptionListView")
public class JobDescriptionListView extends StandardListView<JobDescription> {

    @Autowired
    private RecruitmentPipelineOrchestrator orchestrator;

    @Autowired
    private Notifications notifications;

    @ViewComponent
    private Button startPipelineBtn;

    @Subscribe("startPipelineBtn")
    public void onStartPipelineBtnClick(ClickEvent<Button> event) {
        JobDescription selected = getSingleSelectedItem();
        if (selected == null) {
            notifications.create("Please select a job description first.")
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }

        try {
            orchestrator.startPipeline(selected.getId());
            notifications.create("Recruitment pipeline started for: " + selected.getTitle())
                    .withType(Notifications.Type.SUCCESS)
                    .show();
        } catch (Exception e) {
            notifications.create("Failed to start pipeline: " + e.getMessage())
                    .withType(Notifications.Type.ERROR)
                    .show();
        }
    }

    private JobDescription getSingleSelectedItem() {
        var items = getLookupComponent().getSelectedItems();
        if (items == null || items.isEmpty()) {
            return null;
        }
        return items.iterator().next();
    }
}
