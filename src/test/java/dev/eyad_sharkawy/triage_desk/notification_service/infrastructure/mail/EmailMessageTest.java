package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EmailMessageTest {

    @Test
    @DisplayName("Should create EmailMessage with unmodifiable defensive copy of variables")
    void shouldCreateEmailMessageWithDefensiveCopy() {
        Map<String, Object> mutableVariables = new HashMap<>();
        mutableVariables.put("firstName", "Eyad");

        EmailMessage message =
                new EmailMessage(
                        "eyad@example.com",
                        "Welcome",
                        "email/tenant-verification",
                        mutableVariables);

        mutableVariables.put("firstName", "Mutated");

        assertThat(message.to()).isEqualTo("eyad@example.com");
        assertThat(message.subject()).isEqualTo("Welcome");
        assertThat(message.templateName()).isEqualTo("email/tenant-verification");
        Map<String, Object> variables = message.variables();
        assertThat(variables).containsEntry("firstName", "Eyad");
        assertThatThrownBy(() -> variables.put("extra", "value"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("Should reject blank recipient, subject, or template name")
    void shouldRejectBlankFields() {
        Map<String, Object> vars = Map.of("key", "value");

        assertThatThrownBy(() -> new EmailMessage("  ", "Subject", "template", vars))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Recipient email");

        assertThatThrownBy(() -> new EmailMessage("user@example.com", " ", "template", vars))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Email subject");

        assertThatThrownBy(() -> new EmailMessage("user@example.com", "Subject", "", vars))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Template name");
    }
}
