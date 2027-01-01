package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.eyad_sharkawy.triage_desk.common.context.TenantContext;
import dev.eyad_sharkawy.triage_desk.common.events.EventTypes;
import dev.eyad_sharkawy.triage_desk.common.events.KafkaEventHeaders;
import dev.eyad_sharkawy.triage_desk.common.events.TenantVerificationRequestedEvent;
import dev.eyad_sharkawy.triage_desk.common.events.TicketCreatedEvent;
import dev.eyad_sharkawy.triage_desk.notification_service.application.service.NotificationDispatchService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@NullMarked
@RequiredArgsConstructor
public class NotificationEventListener {

    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final NotificationDispatchService dispatchService;

    @KafkaListener(
            topics = "${app.notification.notifications-topic}",
            groupId = "${spring.application.name}")
    public void onNotificationEvent(ConsumerRecord<String, String> consumerRecord)
            throws JsonProcessingException {
        String eventType = requireEventType(consumerRecord, "notifications");

        if (EventTypes.TENANT_VERIFICATION_REQUESTED.equals(eventType)) {
            String payload = requirePayload(consumerRecord, "notifications");
            TenantVerificationRequestedEvent event =
                    objectMapper.readValue(payload, TenantVerificationRequestedEvent.class);
            validate(event);
            dispatchService.sendOnboardingVerification(event);
            return;
        }

        log.debug("Ignoring unsupported notification event type '{}'", eventType);
    }

    @KafkaListener(
            topics = "${app.notification.tickets-topic}",
            groupId = "${spring.application.name}")
    public void onTicketEvent(ConsumerRecord<String, String> consumerRecord)
            throws JsonProcessingException {
        String eventType = requireEventType(consumerRecord, "tickets");

        if (EventTypes.TICKET_CREATED.equals(eventType)) {
            String payload = requirePayload(consumerRecord, "tickets");
            TicketCreatedEvent event = objectMapper.readValue(payload, TicketCreatedEvent.class);
            validate(event);

            TenantContext.setTenantId(event.tenantId());
            try {
                dispatchService.sendTicketCreated(event);
            } finally {
                TenantContext.clear();
            }
            return;
        }

        log.debug("Ignoring unsupported ticket event type '{}'", eventType);
    }

    private String requireEventType(
            ConsumerRecord<String, String> consumerRecord, String topicLabel) {
        String eventType = extractHeader(consumerRecord, KafkaEventHeaders.EVENT_TYPE);
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException(
                    "Missing X-Event-Type header on " + topicLabel + " topic");
        }
        return eventType;
    }

    private String requirePayload(
            ConsumerRecord<String, String> consumerRecord, String topicLabel) {
        String payload = consumerRecord.value();
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException("Empty payload on " + topicLabel + " topic");
        }
        return payload;
    }

    private <T> void validate(T event) {
        Set<ConstraintViolation<T>> violations = validator.validate(event);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }

    private @Nullable String extractHeader(
            ConsumerRecord<String, String> consumerRecord, String headerName) {
        Header header = consumerRecord.headers().lastHeader(headerName);
        if (header == null || header.value() == null) {
            return null;
        }
        return new String(header.value(), StandardCharsets.UTF_8);
    }
}
