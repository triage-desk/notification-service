package dev.eyad_sharkawy.triage_desk.notification_service.application.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.eyad_sharkawy.triage_desk.common.domain.TicketPriority;
import dev.eyad_sharkawy.triage_desk.common.events.TenantVerificationRequestedEvent;
import dev.eyad_sharkawy.triage_desk.common.events.TicketCreatedEvent;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.dedup.EmailDeduplicationStore;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.mail.EmailDeliveryException;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.mail.EmailSender;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NotificationDispatchServiceTest {

    private EmailDeduplicationStore deduplicationStore;
    private EmailSender emailSender;
    private NotificationDispatchService dispatchService;

    @BeforeEach
    void setUp() {
        deduplicationStore = mock(EmailDeduplicationStore.class);
        emailSender = mock(EmailSender.class);
        dispatchService = new NotificationDispatchService(deduplicationStore, emailSender);
    }

    @Test
    @DisplayName("Should send onboarding verification email on first delivery")
    void shouldSendOnboardingVerificationOnFirstDelivery() {
        TenantVerificationRequestedEvent event = sampleVerificationEvent();
        String expectedKey = "notification:sent:onboarding:" + event.eventId();
        when(deduplicationStore.tryAcquire(expectedKey)).thenReturn(true);

        dispatchService.sendOnboardingVerification(event);

        verify(emailSender).sendOnboardingVerification(event);
    }

    @Test
    @DisplayName("Should skip onboarding verification email on duplicate delivery")
    void shouldSkipDuplicateOnboardingVerification() {
        TenantVerificationRequestedEvent event = sampleVerificationEvent();
        String expectedKey = "notification:sent:onboarding:" + event.eventId();
        when(deduplicationStore.tryAcquire(expectedKey)).thenReturn(false);

        dispatchService.sendOnboardingVerification(event);

        verifyNoInteractions(emailSender);
    }

    @Test
    @DisplayName("Should release onboarding dedup key when email delivery fails")
    void shouldReleaseOnboardingDedupKeyOnFailure() {
        TenantVerificationRequestedEvent event = sampleVerificationEvent();
        String expectedKey = "notification:sent:onboarding:" + event.eventId();
        when(deduplicationStore.tryAcquire(expectedKey)).thenReturn(true);
        doThrow(new EmailDeliveryException("SMTP error", new RuntimeException()))
                .when(emailSender)
                .sendOnboardingVerification(event);

        assertThatThrownBy(() -> dispatchService.sendOnboardingVerification(event))
                .isInstanceOf(EmailDeliveryException.class);

        verify(deduplicationStore).release(expectedKey);
    }

    @Test
    @DisplayName("Should send ticket created email on first delivery")
    void shouldSendTicketCreatedOnFirstDelivery() {
        TicketCreatedEvent event = sampleTicketCreatedEvent();
        String expectedKey = "notification:sent:ticket-created:" + event.ticketId();
        when(deduplicationStore.tryAcquire(expectedKey)).thenReturn(true);

        dispatchService.sendTicketCreated(event);

        verify(emailSender).sendTicketCreated(event);
    }

    @Test
    @DisplayName("Should skip ticket created email on duplicate delivery")
    void shouldSkipDuplicateTicketCreated() {
        TicketCreatedEvent event = sampleTicketCreatedEvent();
        String expectedKey = "notification:sent:ticket-created:" + event.ticketId();
        when(deduplicationStore.tryAcquire(expectedKey)).thenReturn(false);

        dispatchService.sendTicketCreated(event);

        verifyNoInteractions(emailSender);
    }

    @Test
    @DisplayName("Should release ticket created dedup key when email delivery fails")
    void shouldReleaseTicketCreatedDedupKeyOnFailure() {
        TicketCreatedEvent event = sampleTicketCreatedEvent();
        String expectedKey = "notification:sent:ticket-created:" + event.ticketId();
        when(deduplicationStore.tryAcquire(expectedKey)).thenReturn(true);
        doThrow(new EmailDeliveryException("SMTP error", new RuntimeException()))
                .when(emailSender)
                .sendTicketCreated(event);

        assertThatThrownBy(() -> dispatchService.sendTicketCreated(event))
                .isInstanceOf(EmailDeliveryException.class);

        verify(deduplicationStore).release(expectedKey);
    }

    private TenantVerificationRequestedEvent sampleVerificationEvent() {
        Instant now = Instant.parse("2026-12-13T14:20:00Z");
        return new TenantVerificationRequestedEvent(
                UUID.randomUUID(),
                "Acme Corp",
                "tenant_acme_123456",
                "owner@acme.com",
                "Jane",
                "Doe",
                "tok-123",
                "http://localhost:4200/onboarding/verify?token=tok-123",
                now,
                now.plusSeconds(1800));
    }

    private TicketCreatedEvent sampleTicketCreatedEvent() {
        Instant now = Instant.parse("2026-12-13T14:20:00Z");
        return new TicketCreatedEvent(
                UUID.fromString("11111111-1111-1111-1111-111111111111"),
                UUID.fromString("22222222-2222-2222-2222-222222222222"),
                UUID.fromString("33333333-3333-3333-3333-333333333333"),
                "customer@acme.com",
                "Need help",
                TicketPriority.MEDIUM,
                now,
                now.plusSeconds(86400));
    }
}
