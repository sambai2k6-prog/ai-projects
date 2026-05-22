package com.talentflow.app.view.candidate;

import com.talentflow.core.entity.Candidate;
import com.talentflow.core.repository.CandidateRepository;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.textfield.NumberField;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Route("candidates")
@ViewController("talentflow_CandidateListView")
public class CandidateListView extends StandardListView<Candidate> {

    @Autowired
    private CandidateRepository candidateRepository;

    @ViewComponent
    private ComboBox<String> sourcePlatformFilter;

    @ViewComponent
    private NumberField minScoreFilter;

    @ViewComponent
    private NumberField maxScoreFilter;

    @Subscribe
    public void onInit(InitEvent event) {
        sourcePlatformFilter.setItems(
                List.of("LinkedIn", "GitHub", "AngelList", "Stack Overflow", "Referral")
        );
        sourcePlatformFilter.setPlaceholder("All platforms");
        sourcePlatformFilter.setClearButtonVisible(true);

        minScoreFilter.setMin(0.0);
        minScoreFilter.setMax(100.0);
        minScoreFilter.setPlaceholder("Min score");

        maxScoreFilter.setMin(0.0);
        maxScoreFilter.setMax(100.0);
        maxScoreFilter.setPlaceholder("Max score");
    }

    @Subscribe("applyFilterBtn")
    public void onApplyFilterBtnClick(ClickEvent<com.vaadin.flow.component.button.Button> event) {
        // Filter application is handled via the data loader configuration
        // and JMIX CollectionContainer binding
        getViewData().loadAll();
    }

    @Subscribe("clearFilterBtn")
    public void onClearFilterBtnClick(ClickEvent<com.vaadin.flow.component.button.Button> event) {
        sourcePlatformFilter.clear();
        minScoreFilter.clear();
        maxScoreFilter.clear();
        getViewData().loadAll();
    }
}
