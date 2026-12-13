package dev.eyad_sharkawy.triage_desk.notification_service.application.service;

import dev.eyad_sharkawy.triage_desk.common.events.TenantVerificationRequestedEvent;
import dev.eyad_sharkawy.triage_desk.common.events.TicketCreatedEvent;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.dedup.EmailDeduplicationStore;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.mail.EmailSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NullMarked;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@NullMarked
@RequiredArgsConstructor
public class NotificationDispatchService {

    private static final String ONBOARDING_KEY_PREFIX = "notification:sent:onboarding:";
    private static final String TICKET_CREATED_KEY_PREFIX = "notification:sent:ticket-created:";

    private final EmailDeduplicationStore deduplicationStore;
    private final EmailSender emailSender;

    public void sendOnboardingVerification(TenantVerificationRequestedEvent event) {
        String key = ONBOARDING_KEY_PREFIX + event.eventId();
        dispatchWithDeduplication(
                key,
                () -> emailSender.sendOnboardingVerification(event),
                () ->
                        log.info(
                                "Skipping duplicate onboarding verification event '{}' for tenant"
                                        + " '{}'",
                                event.eventId(),
                                event.tenantSlug()));
    }

    public void sendTicketCreated(TicketCreatedEvent event) {
        String key = TICKET_CREATED_KEY_PREFIX + event.ticketId();
        dispatchWithDeduplication(
                key,
                () -> emailSender.sendTicketCreated(event),
                () ->
                        log.info(
                                "Skipping duplicate ticket created notification for ticket {}",
                                event.ticketId()));
    }

    private void dispatchWithDeduplication(String key, Runnable sendAction, Runnable onDuplicate) {
        if (!deduplicationStore.tryAcquire(key)) {
            onDuplicate.run();
            return;
        }

        try {
            sendAction.run();
        } catch (RuntimeException ex) {
            deduplicationStore.release(key);
            throw ex;
        }
    }
}
