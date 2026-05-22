package com.talentflow.agent.email;

import com.talentflow.core.entity.InterviewSchedule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.quartz.Job;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.JobExecutionContext;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.springframework.stereotype.Service;

import java.util.Date;

@Service
@Slf4j
@RequiredArgsConstructor
public class QuartzSchedulerService {

    /**
     * Fully-qualified class name of the interview trigger job in talentflow-agent-interview.
     * Resolved at runtime when the interview module is on the classpath.
     */
    private static final String INTERVIEW_JOB_CLASS = "com.talentflow.agent.interview.InterviewTriggerJob";

    private final Scheduler scheduler;

    /**
     * Schedules a Quartz job to trigger the AI interview at the scheduled time.
     * The job class ({@code InterviewTriggerJob}) lives in talentflow-agent-interview and is
     * resolved by Quartz at execution time when both modules are present in the application.
     *
     * @param schedule the persisted InterviewSchedule entity
     */
    @SuppressWarnings("unchecked")
    public void scheduleInterviewJob(InterviewSchedule schedule) {
        String jobKey     = "interview-" + schedule.getId();
        String triggerKey = "trigger-" + schedule.getId();

        log.info("[QuartzSchedulerService] Scheduling interview job {} for {}",
                jobKey, schedule.getScheduledAt());

        try {
            Class<? extends Job> jobClass =
                    (Class<? extends Job>) Class.forName(INTERVIEW_JOB_CLASS);

            JobDetail job = JobBuilder.newJob(jobClass)
                    .withIdentity(jobKey, "interview-jobs")
                    .usingJobData("scheduleId", schedule.getId().toString())
                    .storeDurably()
                    .build();

            Trigger trigger = TriggerBuilder.newTrigger()
                    .withIdentity(triggerKey, "interview-triggers")
                    .startAt(Date.from(schedule.getScheduledAt()))
                    .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                            .withMisfireHandlingInstructionFireNow())
                    .build();

            if (scheduler.checkExists(job.getKey())) {
                log.warn("[QuartzSchedulerService] Job {} already exists, rescheduling", jobKey);
                scheduler.deleteJob(job.getKey());
            }

            scheduler.scheduleJob(job, trigger);
            log.info("[QuartzSchedulerService] Interview job {} scheduled for {}",
                    jobKey, schedule.getScheduledAt());

        } catch (ClassNotFoundException e) {
            log.error("[QuartzSchedulerService] InterviewTriggerJob class not found — " +
                      "ensure talentflow-agent-interview is on the classpath: {}", e.getMessage());
            throw new RuntimeException("InterviewTriggerJob class not found", e);
        } catch (SchedulerException e) {
            log.error("[QuartzSchedulerService] Failed to schedule interview job {}: {}",
                    jobKey, e.getMessage());
            throw new RuntimeException("Failed to schedule interview job", e);
        }
    }
}
