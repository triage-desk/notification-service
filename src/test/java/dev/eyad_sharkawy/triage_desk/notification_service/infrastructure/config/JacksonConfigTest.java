package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.eyad_sharkawy.triage_desk.common.domain.TicketPriority;
import dev.eyad_sharkawy.triage_desk.common.events.TenantVerificationRequestedEvent;
import dev.eyad_sharkawy.triage_desk.common.events.TicketCreatedEvent;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JacksonConfigTest {

    private final ObjectMapper objectMapper = new JacksonConfig().objectMapper();

    @Test
    @DisplayName("Should serialize Instant as ISO-8601 and round-trip notification events")
    void shouldRoundTripEventsWithIso8601Instants() throws Exception {
        Instant requestedAt = Instant.parse("2026-12-13T14:20:00Z");
        Instant expiresAt = Instant.parse("2026-12-13T14:50:00Z");
        TenantVerificationRequestedEvent verificationEvent =
                new TenantVerificationRequestedEvent(
                        UUID.randomUUID(),
                        "Acme Corp",
                        "tenant_acme_123456",
                        "owner@acme.com",
                        "Jane",
                        "Doe",
                        "tok-123",
                        "http://localhost:4200/onboarding/verify?token=tok-123",
                        requestedAt,
                        expiresAt);

        String verificationJson = objectMapper.writeValueAsString(verificationEvent);
        assertThat(verificationJson).contains("2026-12-13T14:20:00Z");
        assertThat(objectMapper.readValue(verificationJson, TenantVerificationRequestedEvent.class))
                .isEqualTo(verificationEvent);

        TicketCreatedEvent ticketEvent =
                new TicketCreatedEvent(
                        UUID.fromString("11111111-1111-1111-1111-111111111111"),
                        UUID.fromString("22222222-2222-2222-2222-222222222222"),
                        UUID.fromString("33333333-3333-3333-3333-333333333333"),
                        "customer@acme.com",
                        "Cannot reset password",
                        TicketPriority.HIGH,
                        requestedAt,
                        expiresAt);

        String ticketJson = objectMapper.writeValueAsString(ticketEvent);
        assertThat(ticketJson).contains("2026-12-13T14:50:00Z");
        assertThat(objectMapper.readValue(ticketJson, TicketCreatedEvent.class))
                .isEqualTo(ticketEvent);
    }

    @Test
    @DisplayName("Should fall back to TicketPriority.NONE for unknown priority values")
    void shouldFallbackToNoneForUnknownTicketPriority() throws Exception {
        String jsonWithUnknownPriority =
                """
                {
                  "ticketId": "11111111-1111-1111-1111-111111111111",
                  "tenantId": "22222222-2222-2222-2222-222222222222",
                  "customerId": "33333333-3333-3333-3333-333333333333",
                  "customerEmail": "customer@acme.com",
                  "subject": "Cannot reset password",
                  "priority": "CRITICAL",
                  "createdAt": "2026-12-13T14:20:00Z",
                  "slaDueAt": "2026-12-13T14:50:00Z"
                }
                """;

        TicketCreatedEvent deserialized =
                objectMapper.readValue(jsonWithUnknownPriority, TicketCreatedEvent.class);

        assertThat(deserialized.priority()).isEqualTo(TicketPriority.NONE);
    }
}
