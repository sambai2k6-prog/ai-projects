package com.talentflow.app.view.jobdescription;

import com.talentflow.core.entity.JobDescription;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.ViewController;

@Route("job-descriptions/:id")
@ViewController("talentflow_JobDescriptionDetailView")
public class JobDescriptionDetailView extends StandardDetailView<JobDescription> {
}
