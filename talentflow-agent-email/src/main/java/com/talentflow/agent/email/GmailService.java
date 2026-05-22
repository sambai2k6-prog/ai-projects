package com.talentflow.agent.email;

import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Properties;

@Service
@Slf4j
@RequiredArgsConstructor
public class GmailService {

    @Value("${gmail.from-address}")
    private String fromAddress;

    private final Gmail gmailClient;

    /**
     * Sends an HTML email via the Gmail API.
     *
     * @param to       recipient email address
     * @param subject  email subject
     * @param htmlBody HTML content of the email body
     */
    public void sendHtmlEmail(String to, String subject, String htmlBody) {
        log.info("[GmailService] Sending email to {} with subject '{}'", to, subject);

        try {
            MimeMessage mimeMessage = buildMimeMessage(to, subject, htmlBody);
            Message gmailMessage = encodeMessage(mimeMessage);

            Message sent = gmailClient.users()
                    .messages()
                    .send("me", gmailMessage)
                    .execute();

            log.info("[GmailService] Email sent successfully, messageId={}", sent.getId());

        } catch (MessagingException | IOException e) {
            log.error("[GmailService] Failed to send email to {}: {}", to, e.getMessage());
            throw new RuntimeException("Gmail send failed", e);
        }
    }

    private MimeMessage buildMimeMessage(String to, String subject, String htmlBody)
            throws MessagingException {
        Properties props = new Properties();
        Session session = Session.getDefaultInstance(props, null);

        MimeMessage email = new MimeMessage(session);
        email.setFrom(new InternetAddress(fromAddress));
        email.addRecipient(jakarta.mail.Message.RecipientType.TO, new InternetAddress(to));
        email.setSubject(subject, "UTF-8");
        email.setContent(htmlBody, "text/html; charset=UTF-8");
        return email;
    }

    private Message encodeMessage(MimeMessage mimeMessage) throws MessagingException, IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        mimeMessage.writeTo(buffer);
        byte[] rawBytes = buffer.toByteArray();
        String encodedEmail = Base64.getUrlEncoder().encodeToString(rawBytes);
        return new Message().setRaw(encodedEmail);
    }
}
