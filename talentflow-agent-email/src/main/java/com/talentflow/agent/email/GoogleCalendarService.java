package com.talentflow.agent.email;

import com.google.api.client.util.DateTime;
import com.google.api.services.calendar.Calendar;
import com.google.api.services.calendar.model.Event;
import com.google.api.services.calendar.model.EventAttendee;
import com.google.api.services.calendar.model.EventDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class GoogleCalendarService {

    private final Calendar calendarClient;

    /**
     * Creates a Google Calendar event for an interview.
     *
     * @param attendeeEmail email address of the candidate
     * @param title         event title
     * @param start         UTC instant when the interview starts
     * @param durationMins  duration in minutes
     * @param videoUrl      video room URL included in description and location
     * @return the created Google Calendar event ID
     */
    public String createEvent(String attendeeEmail,
                              String title,
                              Instant start,
                              int durationMins,
                              String videoUrl) {
        log.info("[GoogleCalendarService] Creating calendar event '{}' for {}", title, attendeeEmail);

        Instant end = start.plusSeconds((long) durationMins * 60);

        EventDateTime startDt = new EventDateTime()
                .setDateTime(new DateTime(start.toEpochMilli()))
                .setTimeZone("UTC");

        EventDateTime endDt = new EventDateTime()
                .setDateTime(new DateTime(end.toEpochMilli()))
                .setTimeZone("UTC");

        String description = String.format(
                "TalentFlow AI Interview%n%nJoin via: %s%n%n" +
                "This is an AI-facilitated technical interview. Please join the video room at the scheduled time.",
                videoUrl);

        EventAttendee attendee = new EventAttendee()
                .setEmail(attendeeEmail)
                .setDisplayName(attendeeEmail);

        Event event = new Event()
                .setSummary(title)
                .setDescription(description)
                .setLocation(videoUrl)
                .setStart(startDt)
                .setEnd(endDt)
                .setAttendees(List.of(attendee));

        try {
            Event created = calendarClient.events()
                    .insert("primary", event)
                    .setSendUpdates("all")
                    .execute();

            log.info("[GoogleCalendarService] Created event {} for {}", created.getId(), attendeeEmail);
            return created.getId();

        } catch (IOException e) {
            log.error("[GoogleCalendarService] Failed to create calendar event: {}", e.getMessage());
            throw new RuntimeException("Google Calendar event creation failed", e);
        }
    }
}
