package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.eyad_sharkawy.triage_desk.common.domain.TicketPriority;
import dev.eyad_sharkawy.triage_desk.common.events.TenantVerificationRequestedEvent;
import dev.eyad_sharkawy.triage_desk.common.events.TicketCreatedEvent;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.config.NotificationProperties;
import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.Duration;
import java.time.Instant;
import java.util.Properties;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

class GmailEmailSenderTest {

    private JavaMailSender mailSender;
    private GmailEmailSender gmailEmailSender;

    @BeforeEach
    void setUp() {
        mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage())
                .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));

        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");

        SpringTemplateEngine templateEngine = new SpringTemplateEngine();
        templateEngine.setTemplateResolver(resolver);

        gmailEmailSender = new GmailEmailSender(mailSender, templateEngine, validProperties());
    }

    @Test
    @DisplayName("Should render tenant verification template and dispatch MIME email via SMTP")
    void shouldSendOnboardingVerificationEmail() throws Exception {
        Instant requestedAt = Instant.parse("2026-12-13T14:20:00Z");
        Instant expiresAt = Instant.parse("2026-12-13T14:50:00Z");
        TenantVerificationRequestedEvent event =
                new TenantVerificationRequestedEvent(
                        UUID.randomUUID(),
                        "Acme Corp",
                        "tenant_acme_123456",
                        "owner@acme.com",
                        "Jane",
                        "Doe",
                        "tok-abc",
                        "http://localhost:4200/onboarding/verify?token=tok-abc",
                        requestedAt,
                        expiresAt);

        MimeMessage captured = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(captured);

        gmailEmailSender.sendOnboardingVerification(event);

        verify(mailSender).send(captured);
        assertThat(captured.getSubject()).isEqualTo("Verify your Triage Desk workspace: Acme Corp");
        assertThat(captured.getAllRecipients())
                .extracting(Address::toString)
                .containsExactly("owner@acme.com");
        assertThat(captured.getFrom())
                .extracting(Address::toString)
                .anySatisfy(from -> assertThat(from).contains("noreply@triage-desk.dev"));

        String htmlContent = extractText(captured);
        assertThat(htmlContent)
                .contains("Jane")
                .contains("Acme Corp")
                .contains("tenant_acme_123456")
                .contains("http://localhost:4200/onboarding/verify?token=tok-abc")
                .contains("Dec 13, 2026 14:50 UTC");
    }

    @Test
    @DisplayName(
            "Should render ticket created template without internal priority and dispatch email")
    void shouldSendTicketCreatedEmailWithoutPriority() throws Exception {
        UUID ticketId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID tenantId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        UUID customerId = UUID.fromString("33333333-3333-3333-3333-333333333333");
        Instant createdAt = Instant.parse("2026-12-13T14:00:00Z");
        Instant slaDueAt = Instant.parse("2026-12-14T14:00:00Z");

        TicketCreatedEvent event =
                new TicketCreatedEvent(
                        ticketId,
                        tenantId,
                        customerId,
                        "customer@acme.com",
                        "VPN login broken",
                        TicketPriority.URGENT,
                        createdAt,
                        slaDueAt);

        MimeMessage captured = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(captured);

        gmailEmailSender.sendTicketCreated(event);

        verify(mailSender).send(captured);
        assertThat(captured.getSubject())
                .isEqualTo("[Triage Desk] Ticket Received: VPN login broken");
        assertThat(captured.getAllRecipients())
                .extracting(Address::toString)
                .containsExactly("customer@acme.com");

        String htmlContent = extractText(captured);
        assertThat(htmlContent)
                .contains(ticketId.toString())
                .contains("VPN login broken")
                .contains("Dec 14, 2026 14:00 UTC")
                .doesNotContain("URGENT")
                .doesNotContain("Priority");
    }

    @Test
    @DisplayName("Should wrap MailException in EmailDeliveryException preserving root cause")
    void shouldWrapMailExceptionPreservingCause() {
        TenantVerificationRequestedEvent event =
                new TenantVerificationRequestedEvent(
                        UUID.randomUUID(),
                        "Acme Corp",
                        "tenant_acme_123456",
                        "owner@acme.com",
                        "Jane",
                        "Doe",
                        "tok-abc",
                        "http://localhost:4200/onboarding/verify?token=tok-abc",
                        Instant.now(),
                        Instant.now().plusSeconds(1800));

        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender)
                .send(any(MimeMessage.class));

        assertThatThrownBy(() -> gmailEmailSender.sendOnboardingVerification(event))
                .isInstanceOf(EmailDeliveryException.class)
                .hasMessageContaining("Failed to send email")
                .hasCauseInstanceOf(MailSendException.class);
    }

    @Test
    @DisplayName(
            "Should wrap MessagingException in EmailDeliveryException when recipient address is"
                    + " invalid")
    void shouldWrapMessagingExceptionWhenFromAddressInvalid() {
        TicketCreatedEvent event =
                new TicketCreatedEvent(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "invalid address with spaces",
                        "Billing issue",
                        TicketPriority.LOW,
                        Instant.now(),
                        Instant.now().plusSeconds(3600));

        assertThatThrownBy(() -> gmailEmailSender.sendTicketCreated(event))
                .isInstanceOf(EmailDeliveryException.class)
                .hasCauseInstanceOf(MessagingException.class);
    }

    private NotificationProperties validProperties() {
        return new NotificationProperties(
                "noreply@triage-desk.dev",
                "Triage Desk",
                "triage-desk.command.notifications",
                "triage-desk.command.tickets",
                Duration.ofHours(24),
                true);
    }

    private String extractText(MimeMessage message) throws Exception {
        Object content = message.getContent();
        if (content instanceof jakarta.mail.Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                Object partContent = multipart.getBodyPart(i).getContent();
                if (partContent instanceof jakarta.mail.Multipart nested) {
                    for (int j = 0; j < nested.getCount(); j++) {
                        if (nested.getBodyPart(j).getContent() instanceof String html) {
                            return html;
                        }
                    }
                } else if (partContent instanceof String html) {
                    return html;
                }
            }
        }
        return String.valueOf(content);
    }
}
