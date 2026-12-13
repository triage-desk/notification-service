package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.mail;

import dev.eyad_sharkawy.triage_desk.common.events.TenantVerificationRequestedEvent;
import dev.eyad_sharkawy.triage_desk.common.events.TicketCreatedEvent;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface EmailSender {

    void sendOnboardingVerification(TenantVerificationRequestedEvent event);

    void sendTicketCreated(TicketCreatedEvent event);
}
