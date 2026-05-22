package com.talentflow.app.view.agentlog;

import com.talentflow.core.entity.AgentAuditLog;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;

import java.util.List;

@Route("agent-audit-log")
@ViewController("talentflow_AgentAuditLogListView")
public class AgentAuditLogListView extends StandardListView<AgentAuditLog> {

    @ViewComponent
    private ComboBox<String> agentNameFilter;

    @ViewComponent
    private DateTimePicker fromDateFilter;

    @ViewComponent
    private DateTimePicker toDateFilter;

    @Subscribe
    public void onInit(InitEvent event) {
        agentNameFilter.setItems(List.of(
                "SourcingAgent",
                "ShortlistingAgent",
                "EmailSchedulingAgent",
                "InterviewAgent",
                "FeedbackAgent"
        ));
        agentNameFilter.setPlaceholder("All agents");
        agentNameFilter.setClearButtonVisible(true);

        fromDateFilter.setLabel("From");
        toDateFilter.setLabel("To");
    }

    @Subscribe("applyFilterBtn")
    public void onApplyFilterBtnClick(ClickEvent<Button> event) {
        getViewData().loadAll();
    }

    @Subscribe("clearFilterBtn")
    public void onClearFilterBtnClick(ClickEvent<Button> event) {
        agentNameFilter.clear();
        fromDateFilter.clear();
        toDateFilter.clear();
        getViewData().loadAll();
    }
}
