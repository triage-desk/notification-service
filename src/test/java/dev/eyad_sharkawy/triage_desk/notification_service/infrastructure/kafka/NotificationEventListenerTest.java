package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.eyad_sharkawy.triage_desk.common.context.TenantContext;
import dev.eyad_sharkawy.triage_desk.common.domain.TicketPriority;
import dev.eyad_sharkawy.triage_desk.common.events.EventTypes;
import dev.eyad_sharkawy.triage_desk.common.events.KafkaEventHeaders;
import dev.eyad_sharkawy.triage_desk.common.events.TenantVerificationRequestedEvent;
import dev.eyad_sharkawy.triage_desk.common.events.TicketCreatedEvent;
import dev.eyad_sharkawy.triage_desk.notification_service.application.service.NotificationDispatchService;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.config.JacksonConfig;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NotificationEventListenerTest {

    private final ObjectMapper objectMapper = new JacksonConfig().objectMapper();
    private ValidatorFactory validatorFactory;
    private NotificationDispatchService dispatchService;
    private NotificationEventListener listener;

    @BeforeEach
    void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        Validator validator = validatorFactory.getValidator();
        dispatchService = mock(NotificationDispatchService.class);
        listener = new NotificationEventListener(objectMapper, validator, dispatchService);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        validatorFactory.close();
    }

    @Test
    @DisplayName("Should dispatch valid TenantVerificationRequestedEvent")
    void shouldDispatchValidOnboardingVerificationEvent() throws Exception {
        Instant now = Instant.parse("2026-12-13T14:20:00Z");
        TenantVerificationRequestedEvent event =
                new TenantVerificationRequestedEvent(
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
        ConsumerRecord<String, String> consumerRecord =
                recordWithHeader(
                        "triage-desk.command.notifications",
                        "tenant_acme_123456",
                        objectMapper.writeValueAsString(event),
                        EventTypes.TENANT_VERIFICATION_REQUESTED);

        listener.onNotificationEvent(consumerRecord);

        verify(dispatchService).sendOnboardingVerification(event);
    }

    @Test
    @DisplayName("Should ignore unsupported event type on notifications topic")
    void shouldIgnoreUnsupportedNotificationEventType() throws Exception {
        ConsumerRecord<String, String> consumerRecord =
                recordWithHeader(
                        "triage-desk.command.notifications",
                        "key",
                        "{}",
                        "SomeFutureNotificationEvent");

        listener.onNotificationEvent(consumerRecord);

        verifyNoInteractions(dispatchService);
    }

    @Test
    @DisplayName("Should reject missing, blank, malformed, or invalid notification records")
    void shouldRejectInvalidNotificationRecords() throws Exception {
        ConsumerRecord<String, String> missingHeader =
                new ConsumerRecord<>("triage-desk.command.notifications", 0, 0L, "k", "{}");
        assertThatThrownBy(() -> listener.onNotificationEvent(missingHeader))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("X-Event-Type");

        ConsumerRecord<String, String> blankHeader =
                recordWithHeader("triage-desk.command.notifications", "k", "{}", "   ");
        assertThatThrownBy(() -> listener.onNotificationEvent(blankHeader))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("X-Event-Type");

        ConsumerRecord<String, String> emptyPayload =
                recordWithHeader(
                        "triage-desk.command.notifications",
                        "k",
                        " ",
                        EventTypes.TENANT_VERIFICATION_REQUESTED);
        assertThatThrownBy(() -> listener.onNotificationEvent(emptyPayload))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Empty payload");

        ConsumerRecord<String, String> malformedJson =
                recordWithHeader(
                        "triage-desk.command.notifications",
                        "k",
                        "{not-json",
                        EventTypes.TENANT_VERIFICATION_REQUESTED);
        assertThatThrownBy(() -> listener.onNotificationEvent(malformedJson))
                .isInstanceOf(JsonProcessingException.class);

        Instant now = Instant.now();
        TenantVerificationRequestedEvent invalidEmailEvent =
                new TenantVerificationRequestedEvent(
                        UUID.randomUUID(),
                        "Acme Corp",
                        "tenant_acme_123456",
                        "not-an-email",
                        "Jane",
                        "Doe",
                        "tok-123",
                        "http://localhost:4200/onboarding/verify?token=tok-123",
                        now,
                        now.plusSeconds(1800));
        ConsumerRecord<String, String> invalidEventRecord =
                recordWithHeader(
                        "triage-desk.command.notifications",
                        "k",
                        objectMapper.writeValueAsString(invalidEmailEvent),
                        EventTypes.TENANT_VERIFICATION_REQUESTED);
        assertThatThrownBy(() -> listener.onNotificationEvent(invalidEventRecord))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    @DisplayName("Should dispatch TicketCreatedEvent with TenantContext set and cleared afterward")
    void shouldDispatchTicketCreatedWithTenantContextLifecycle() throws Exception {
        UUID tenantId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        TicketCreatedEvent event =
                new TicketCreatedEvent(
                        UUID.fromString("11111111-1111-1111-1111-111111111111"),
                        tenantId,
                        UUID.fromString("33333333-3333-3333-3333-333333333333"),
                        "customer@acme.com",
                        "Account locked",
                        TicketPriority.HIGH,
                        Instant.parse("2026-12-13T14:00:00Z"),
                        Instant.parse("2026-12-14T14:00:00Z"));

        AtomicReference<UUID> capturedTenantId = new AtomicReference<>();
        doAnswer(
                        inv -> {
                            capturedTenantId.set(TenantContext.getTenantId());
                            return null;
                        })
                .when(dispatchService)
                .sendTicketCreated(any(TicketCreatedEvent.class));

        ConsumerRecord<String, String> consumerRecord =
                recordWithHeader(
                        "triage-desk.command.tickets",
                        event.ticketId().toString(),
                        objectMapper.writeValueAsString(event),
                        EventTypes.TICKET_CREATED);

        listener.onTicketEvent(consumerRecord);

        assertThat(capturedTenantId.get()).isEqualTo(tenantId);
        assertThat(TenantContext.getTenantId()).isNull();
        verify(dispatchService).sendTicketCreated(event);
    }

    @Test
    @DisplayName("Should clear TenantContext even when ticket dispatch throws")
    void shouldClearTenantContextWhenTicketDispatchThrows() throws Exception {
        UUID tenantId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        TicketCreatedEvent event =
                new TicketCreatedEvent(
                        UUID.fromString("11111111-1111-1111-1111-111111111111"),
                        tenantId,
                        UUID.fromString("33333333-3333-3333-3333-333333333333"),
                        "customer@acme.com",
                        "Account locked",
                        TicketPriority.HIGH,
                        Instant.parse("2026-12-13T14:00:00Z"),
                        Instant.parse("2026-12-14T14:00:00Z"));

        doAnswer(
                        inv -> {
                            throw new IllegalStateException("Simulated SMTP error");
                        })
                .when(dispatchService)
                .sendTicketCreated(event);

        ConsumerRecord<String, String> consumerRecord =
                recordWithHeader(
                        "triage-desk.command.tickets",
                        event.ticketId().toString(),
                        objectMapper.writeValueAsString(event),
                        EventTypes.TICKET_CREATED);

        assertThatThrownBy(() -> listener.onTicketEvent(consumerRecord))
                .isInstanceOf(IllegalStateException.class);
        assertThat(TenantContext.getTenantId()).isNull();
    }

    @Test
    @DisplayName("Should ignore unsupported ticket event types and reject invalid ticket records")
    void shouldHandleUnsupportedAndInvalidTicketRecords() {
        ConsumerRecord<String, String> unsupported =
                recordWithHeader(
                        "triage-desk.command.tickets", "k", "{}", EventTypes.TICKET_ASSIGNED);

        try {
            listener.onTicketEvent(unsupported);
        } catch (JsonProcessingException ex) {
            throw new AssertionError("Should not fail on unsupported ticket event", ex);
        }
        verifyNoInteractions(dispatchService);

        ConsumerRecord<String, String> missingHeader =
                new ConsumerRecord<>("triage-desk.command.tickets", 0, 0L, "k", "{}");
        assertThatThrownBy(() -> listener.onTicketEvent(missingHeader))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("X-Event-Type");

        ConsumerRecord<String, String> nullPayload =
                recordWithHeader(
                        "triage-desk.command.tickets", "k", null, EventTypes.TICKET_CREATED);
        assertThatThrownBy(() -> listener.onTicketEvent(nullPayload))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Empty payload");
    }

    private ConsumerRecord<String, String> recordWithHeader(
            String topic, String key, String value, String eventType) {
        ConsumerRecord<String, String> consumerRecord =
                new ConsumerRecord<>(topic, 0, 0L, key, value);
        consumerRecord
                .headers()
                .add(KafkaEventHeaders.EVENT_TYPE, eventType.getBytes(StandardCharsets.UTF_8));
        return consumerRecord;
    }
}
