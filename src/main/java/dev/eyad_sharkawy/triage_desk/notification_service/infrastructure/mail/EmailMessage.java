package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.mail;

import java.util.Map;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record EmailMessage(
        String to, String subject, String templateName, Map<String, Object> variables) {
    public EmailMessage {
        if (to.isBlank()) {
            throw new IllegalArgumentException("Recipient email must not be blank");
        }
        if (subject.isBlank()) {
            throw new IllegalArgumentException("Email subject must not be blank");
        }
        if (templateName.isBlank()) {
            throw new IllegalArgumentException("Template name must not be blank");
        }
        variables = Map.copyOf(variables);
    }
}
