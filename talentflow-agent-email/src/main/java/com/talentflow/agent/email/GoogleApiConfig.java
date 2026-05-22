package com.talentflow.agent.email;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.calendar.Calendar;
import com.google.api.services.calendar.CalendarScopes;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.GmailScopes;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;

@Configuration
@Slf4j
public class GoogleApiConfig {

    private static final String APPLICATION_NAME = "TalentFlow AI";
    private static final GsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();

    @Value("${google.credentials-path}")
    private String credentialsPath;

    @Bean
    public GoogleCredentials googleCredentials() throws IOException {
        log.info("[GoogleApiConfig] Loading Google service account credentials from {}", credentialsPath);
        try (FileInputStream credentialsStream = new FileInputStream(credentialsPath)) {
            return GoogleCredentials.fromStream(credentialsStream)
                    .createScoped(List.of(
                            CalendarScopes.CALENDAR,
                            GmailScopes.GMAIL_SEND
                    ));
        }
    }

    @Bean
    public Calendar calendarClient(GoogleCredentials googleCredentials)
            throws GeneralSecurityException, IOException {
        HttpCredentialsAdapter adapter = new HttpCredentialsAdapter(googleCredentials);
        return new Calendar.Builder(
                GoogleNetHttpTransport.newTrustedTransport(),
                JSON_FACTORY,
                adapter)
                .setApplicationName(APPLICATION_NAME)
                .build();
    }

    @Bean
    public Gmail gmailClient(GoogleCredentials googleCredentials)
            throws GeneralSecurityException, IOException {
        HttpCredentialsAdapter adapter = new HttpCredentialsAdapter(googleCredentials);
        return new Gmail.Builder(
                GoogleNetHttpTransport.newTrustedTransport(),
                JSON_FACTORY,
                adapter)
                .setApplicationName(APPLICATION_NAME)
                .build();
    }
}
