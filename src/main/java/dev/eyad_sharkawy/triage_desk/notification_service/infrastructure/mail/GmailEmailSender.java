package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.mail;

import dev.eyad_sharkawy.triage_desk.common.events.TenantVerificationRequestedEvent;
import dev.eyad_sharkawy.triage_desk.common.events.TicketCreatedEvent;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.config.NotificationProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NullMarked;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

@Slf4j
@Service
@NullMarked
@RequiredArgsConstructor
public class GmailEmailSender implements EmailSender {

    private static final DateTimeFormatter EMAIL_DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final NotificationProperties properties;

    @Override
    public void sendOnboardingVerification(TenantVerificationRequestedEvent event) {
        Map<String, Object> variables =
                Map.of(
                        "firstName", event.firstName(),
                        "tenantName", event.tenantName(),
                        "tenantSlug", event.tenantSlug(),
                        "verificationLink", event.verificationLink(),
                        "expiresAt", formatInstant(event.expiresAt()));

        String subject = "Verify your Triage Desk workspace: " + event.tenantName();
        sendHtmlEmail(
                new EmailMessage(
                        event.recipientEmail(), subject, "email/tenant-verification", variables));
        log.info(
                "Dispatched onboarding verification email for tenant '{}' (eventId={})",
                event.tenantSlug(),
                event.eventId());
    }

    @Override
    public void sendTicketCreated(TicketCreatedEvent event) {
        Map<String, Object> variables =
                Map.of(
                        "ticketId", event.ticketId().toString(),
                        "subject", event.subject(),
                        "slaDueAt", formatInstant(event.slaDueAt()));

        String subject = "[Triage Desk] Ticket Received: " + event.subject();
        sendHtmlEmail(
                new EmailMessage(
                        event.customerEmail(), subject, "email/ticket-created", variables));
        log.info(
                "Dispatched ticket created confirmation email for ticket {} (tenantId={})",
                event.ticketId(),
                event.tenantId());
    }

    private void sendHtmlEmail(EmailMessage email) {
        Context context = new Context();
        context.setVariables(email.variables());
        String htmlBody = templateEngine.process(email.templateName(), context);

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper =
                    new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.fromAddress(), properties.fromName());
            helper.setTo(email.to());
            helper.setSubject(email.subject());
            helper.setText(htmlBody, true);

            mailSender.send(mimeMessage);
        } catch (MessagingException | UnsupportedEncodingException | MailException ex) {
            throw new EmailDeliveryException(
                    "Failed to send email '" + email.subject() + "' via SMTP", ex);
        }
    }

    private String formatInstant(Instant instant) {
        return EMAIL_DATE_FORMAT.format(instant);
    }
}
