package com.talentflow.agent.interview;

import com.talentflow.core.entity.InterviewSchedule;
import com.talentflow.core.entity.enums.ScheduleStatus;
import com.talentflow.core.repository.InterviewScheduleRepository;
import lombok.extern.slf4j.Slf4j;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Slf4j
public class InterviewTriggerJob implements Job {

    @Autowired
    private InterviewAgent interviewAgent;

    @Autowired
    private InterviewScheduleRepository scheduleRepository;

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        String scheduleIdStr = context.getMergedJobDataMap().getString("scheduleId");
        if (scheduleIdStr == null || scheduleIdStr.isBlank()) {
            log.error("[InterviewTriggerJob] No scheduleId in job data map");
            throw new JobExecutionException("Missing scheduleId in job data map");
        }

        UUID scheduleId = UUID.fromString(scheduleIdStr);
        log.info("[InterviewTriggerJob] Triggered for scheduleId={}", scheduleId);

        InterviewSchedule schedule = scheduleRepository.findById(scheduleId).orElseThrow(() -> {
            log.error("[InterviewTriggerJob] Schedule not found: {}", scheduleId);
            return new JobExecutionException("Schedule not found: " + scheduleId);
        });

        if (schedule.getStatus() != ScheduleStatus.SCHEDULED) {
            log.warn("[InterviewTriggerJob] Schedule {} is in state {} — expected SCHEDULED, skipping",
                    scheduleId, schedule.getStatus());
            return;
        }

        // Transition to IN_PROGRESS before handing off
        schedule.setStatus(ScheduleStatus.IN_PROGRESS);
        scheduleRepository.save(schedule);
        log.info("[InterviewTriggerJob] Schedule {} transitioned to IN_PROGRESS", scheduleId);

        try {
            interviewAgent.conductInterview(scheduleId);
        } catch (Exception e) {
            log.error("[InterviewTriggerJob] Interview failed for schedule {}: {}", scheduleId, e.getMessage());
            throw new JobExecutionException("Interview conduct failed", e);
        }
    }
}
