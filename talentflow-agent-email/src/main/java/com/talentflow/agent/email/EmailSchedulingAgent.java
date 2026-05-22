package com.talentflow.agent.email;

import com.talentflow.core.annotation.AgentAction;
import com.talentflow.core.entity.Candidate;
import com.talentflow.core.entity.InterviewSchedule;
import com.talentflow.core.entity.JobDescription;
import com.talentflow.core.entity.Shortlist;
import com.talentflow.core.entity.enums.ScheduleStatus;
import com.talentflow.core.event.InterviewsScheduledException;
import com.talentflow.core.repository.InterviewScheduleRepository;
import com.talentflow.core.repository.JobDescriptionRepository;
import com.talentflow.core.repository.ShortlistRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class EmailSchedulingAgent {

    private final ChatClient sourcingChatClient;
    private final DailyCoService dailyCoService;
    private final GoogleCalendarService calendarService;
    private final GmailService gmailService;
    private final QuartzSchedulerService quartzService;
    private final ShortlistRepository shortlistRepository;
    private final InterviewScheduleRepository scheduleRepository;
    private final JobDescriptionRepository jobDescRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final DateTimeFormatter DISPLAY_FORMATTER =
            DateTimeFormatter.ofPattern("EEEE, MMMM d yyyy HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    @AgentAction(value = "SCHEDULE_INTERVIEWS", agent = "EmailSchedulingAgent")
    @Transactional
    public List<InterviewSchedule> scheduleInterviews(UUID jobId, List<Instant> proposedTimes) {
        log.info("[EmailSchedulingAgent] Scheduling interviews for job {} with {} proposed times",
                jobId, proposedTimes != null ? proposedTimes.size() : 0);

        List<Shortlist> top3 = shortlistRepository.findTop3ByJobDescriptionIdOrderByFinalScoreDesc(jobId);
        if (top3.isEmpty()) {
            log.warn("[EmailSchedulingAgent] No shortlisted candidates for job {}", jobId);
            return List.of();
        }

        JobDescription jd = jobDescRepository.findById(jobId)
                .orElseThrow(() -> new EntityNotFoundException("Job not found: " + jobId));

        List<Instant> times = (proposedTimes != null && !proposedTimes.isEmpty())
                ? proposedTimes
                : generateDefaultTimes();

        List<InterviewSchedule> schedules = new ArrayList<>();

        for (int i = 0; i < top3.size(); i++) {
            Candidate candidate = top3.get(i).getCandidate();
            Instant scheduledAt = times.size() > i ? times.get(i) : generateDefaultTimes().get(0);

            try {
                InterviewSchedule schedule = scheduleOneCandidate(candidate, jd, scheduledAt);
                schedules.add(schedule);
            } catch (Exception e) {
                log.error("[EmailSchedulingAgent] Failed to schedule interview for {}: {}",
                        candidate.getFullName(), e.getMessage());
            }
        }

        // Publish Kafka event
        InterviewsScheduledException event = new InterviewsScheduledException(
                jobId,
                schedules.stream().map(InterviewSchedule::getId).toList()
        );
        kafkaTemplate.send("talent.interviews.scheduled", jobId.toString(), event);
        log.info("[EmailSchedulingAgent] Published InterviewsScheduledException for job {} ({} scheduled)",
                jobId, schedules.size());

        return schedules;
    }

    private InterviewSchedule scheduleOneCandidate(Candidate candidate,
                                                    JobDescription jd,
                                                    Instant scheduledAt) {
        log.info("[EmailSchedulingAgent] Scheduling interview for {} at {}",
                candidate.getFullName(), scheduledAt);

        // Step 1: Create Daily.co video room
        String roomName = "interview-" + candidate.getId().toString().substring(0, 8);
        VideoRoom room = dailyCoService.createRoom(roomName, scheduledAt, 45);
        log.debug("[EmailSchedulingAgent] Created video room: {}", room.url());

        // Step 2: Create Google Calendar event
        String calendarEventId = calendarService.createEvent(
                candidate.getEmail(),
                "Technical Interview — " + jd.getTitle(),
                scheduledAt,
                45,
                room.url()
        );
        log.debug("[EmailSchedulingAgent] Created calendar event: {}", calendarEventId);

        // Step 3: Generate personalised HTML email via Claude
        String htmlBody = generatePersonalisedEmail(candidate, jd, scheduledAt, room.url());

        // Step 4: Send email via Gmail
        gmailService.sendHtmlEmail(
                candidate.getEmail(),
                "Video Interview Invitation — " + jd.getTitle(),
                htmlBody
        );
        log.debug("[EmailSchedulingAgent] Sent invitation email to {}", candidate.getEmail());

        // Step 5: Persist InterviewSchedule
        InterviewSchedule schedule = new InterviewSchedule();
        schedule.setCandidate(candidate);
        schedule.setJobDescription(jd);
        schedule.setScheduledAt(scheduledAt);
        schedule.setDurationMins(45);
        schedule.setVideoRoomUrl(room.url());
        schedule.setVideoRoomId(room.id());
        schedule.setCalendarEventId(calendarEventId);
        schedule.setEmailSent(true);
        schedule.setStatus(ScheduleStatus.SCHEDULED);
        InterviewSchedule saved = scheduleRepository.save(schedule);

        // Step 6: Register Quartz trigger
        quartzService.scheduleInterviewJob(saved);
        log.info("[EmailSchedulingAgent] Interview fully scheduled for {} (scheduleId={})",
                candidate.getFullName(), saved.getId());

        return saved;
    }

    private String generatePersonalisedEmail(Candidate candidate,
                                              JobDescription jd,
                                              Instant scheduledAt,
                                              String roomUrl) {
        String displayTime = DISPLAY_FORMATTER.format(scheduledAt);

        return sourcingChatClient.prompt()
                .system("""
                        You are a professional recruiter. Write a warm, personalised HTML email
                        invitation for a video interview. Use a professional, encouraging tone.
                        Return ONLY the HTML body content — no <html>, <head>, or <body> tags.
                        Include a clear call-to-action section with the interview details.
                        Format the video link as a prominent clickable button.
                        """)
                .user("""
                        Candidate name:  %s
                        Role applied:    %s
                        Interview time:  %s
                        Video link:      %s
                        Duration:        45 minutes
                        Format:          AI-facilitated video interview with technical questions
                        """.formatted(candidate.getFullName(), jd.getTitle(), displayTime, roomUrl))
                .call()
                .content();
    }

    /**
     * Generates default interview times: today + 1, 2, 3 days at 10:00 UTC.
     */
    private List<Instant> generateDefaultTimes() {
        Instant base = Instant.now()
                .atOffset(ZoneOffset.UTC)
                .toLocalDate()
                .plusDays(1)
                .atTime(10, 0)
                .toInstant(ZoneOffset.UTC);
        return List.of(
                base,
                base.plusSeconds(86400),
                base.plusSeconds(172800)
        );
    }
}
