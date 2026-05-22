# AGENT_EMAIL.md — Agent 3: Email & Interview Scheduling

> **Load this file when:** implementing email, calendar, or video room scheduling.
> **Depends on:** `docs/ENTITIES.md` (InterviewSchedule, Shortlist)
> Package: `com.talentflow.agent.email`

---

## RESPONSIBILITY

For the top 3 shortlisted candidates: create a Daily.co video room,
create a Google Calendar event, send a personalized HTML email via Gmail,
and persist the `InterviewSchedule` record with Quartz trigger registration.

---

## MAIN AGENT CLASS

```java
@Service
@Slf4j
@RequiredArgsConstructor
public class EmailSchedulingAgent {

    private final ChatClient sourcingChatClient;
    private final DailyCoService dailyCoService;
    private final GoogleCalendarService calendarService;
    private final GmailService gmailService;
    private final QuartzSchedulerService quartzService;
    private final ShortlistRepository shortlistRepo;
    private final InterviewScheduleRepository scheduleRepo;
    private final JobDescriptionRepository jobDescRepo;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @AgentAction(value = "SCHEDULE_INTERVIEWS", agent = "EmailSchedulingAgent")
    @Transactional
    public List<InterviewSchedule> scheduleInterviews(UUID jobId,
                                                        List<LocalDateTime> proposedTimes) {

        List<Shortlist> top3 = shortlistRepo.findTop3ByJobDescriptionIdOrderByFinalScoreDesc(jobId);
        JobDescription jd   = jobDescRepo.findById(jobId).orElseThrow();
        List<InterviewSchedule> schedules = new ArrayList<>();

        for (int i = 0; i < top3.size(); i++) {
            Candidate candidate = top3.get(i).getCandidate();
            LocalDateTime scheduledTime = proposedTimes.get(i);

            // 1 — Create Daily.co video room
            VideoRoom room = dailyCoService.createRoom(
                "interview-" + candidate.getId(), scheduledTime, 60);

            // 2 — Create Google Calendar event with video link
            String calendarEventId = calendarService.createEvent(
                candidate.getEmail(),
                "Technical Interview — " + jd.getTitle(),
                scheduledTime,
                scheduledTime.plusMinutes(45),
                room.getUrl()
            );

            // 3 — Generate personalised HTML email via Claude
            String htmlBody = generatePersonalisedEmail(candidate, jd, scheduledTime, room.getUrl());

            // 4 — Send via Gmail API
            gmailService.sendHtmlEmail(
                candidate.getEmail(),
                "Video Interview Invitation — " + jd.getTitle(),
                htmlBody
            );

            // 5 — Persist schedule
            InterviewSchedule schedule = new InterviewSchedule();
            schedule.setCandidate(candidate);
            schedule.setJobDescription(jd);
            schedule.setScheduledAt(scheduledTime.toInstant(ZoneOffset.UTC));
            schedule.setDurationMins(45);
            schedule.setVideoRoomUrl(room.getUrl());
            schedule.setVideoRoomId(room.getId());
            schedule.setCalendarEventId(calendarEventId);
            schedule.setEmailSent(true);
            schedule.setStatus(ScheduleStatus.SCHEDULED);
            schedule = scheduleRepo.save(schedule);

            // 6 — Register Quartz trigger
            quartzService.scheduleInterviewJob(schedule);
            schedules.add(schedule);

            log.info("[EmailAgent] Scheduled interview for {} at {}", candidate.getFullName(), scheduledTime);
        }

        kafkaTemplate.send("talent.interviews.scheduled",
            new InterviewsScheduledException(jobId,
                schedules.stream().map(InterviewSchedule::getId).toList()));

        return schedules;
    }

    private String generatePersonalisedEmail(Candidate candidate, JobDescription jd,
                                               LocalDateTime time, String roomUrl) {
        return sourcingChatClient.prompt()
            .system("""
                You are a professional recruiter. Write a warm, personalised HTML email
                invitation for a video interview. Use professional tone. Return ONLY the
                HTML body content — no <html>, <head>, or <body> tags. Include a clear
                call-to-action section with the interview details.
                """)
            .user("""
                Candidate name:  %s
                Role applied:    %s
                Interview time:  %s IST
                Video link:      %s
                Duration:        45 minutes
                Format:          AI-facilitated video interview with technical questions
                """.formatted(candidate.getFullName(), jd.getTitle(), time, roomUrl))
            .call()
            .content();
    }
}
```

---

## SUPPORTING SERVICES

```java
@Service
@RequiredArgsConstructor
public class DailyCoService {
    // POST https://api.daily.co/v1/rooms
    // Headers: Authorization: Bearer ${dailyco.api-key}
    // Body: {"name":"...", "privacy":"private", "properties":{"exp":..., "enable_recording":"cloud"}}

    @Value("${dailyco.api-key}")   private String apiKey;
    @Value("${dailyco.api-url}")   private String apiUrl;
    private final RestClient restClient;

    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 500))
    public VideoRoom createRoom(String name, LocalDateTime start, int durationMins) {
        // Call Daily.co REST API, map response to VideoRoom record
    }
}

public record VideoRoom(String id, String name, String url) {}

// ─────────────────────────────────────────────────────────────────────────────

@Service
@RequiredArgsConstructor
public class GoogleCalendarService {
    // Google Calendar API v3 — service account credentials via OAuth2
    // Creates event with attendee invite + video URL as location/description
    // Returns created event ID

    private final Calendar calendarClient; // com.google.api.services.calendar.Calendar

    public String createEvent(String attendeeEmail, String title,
                               LocalDateTime start, LocalDateTime end,
                               String videoUrl) {
        // Build EventDateTime, set attendee, insert via calendarClient.events().insert(...)
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@Service
@RequiredArgsConstructor
public class GmailService {
    // Gmail API v1 — service account with domain-wide delegation
    // Sends HTML email from recruiter's delegated address
    // Attaches .ics calendar file generated from schedule

    private final Gmail gmailClient; // com.google.api.services.gmail.Gmail

    public void sendHtmlEmail(String to, String subject, String htmlBody) {
        // Build MimeMessage → encode Base64 → users().messages().send(...)
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@Service
@RequiredArgsConstructor
public class QuartzSchedulerService {
    private final Scheduler scheduler;

    public void scheduleInterviewJob(InterviewSchedule schedule) {
        JobDetail job = JobBuilder.newJob(InterviewTriggerJob.class)
            .withIdentity("interview-" + schedule.getId())
            .usingJobData("scheduleId", schedule.getId().toString())
            .storeDurably().build();

        Trigger trigger = TriggerBuilder.newTrigger()
            .withIdentity("trigger-" + schedule.getId())
            .startAt(Date.from(schedule.getScheduledAt()))
            .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                .withMisfireHandlingInstructionFireNow())
            .build();

        scheduler.scheduleJob(job, trigger);
    }
}
```
