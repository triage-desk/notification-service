package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.config;

import java.time.Duration;
import org.jspecify.annotations.NullMarked;
import org.springframework.boot.context.properties.ConfigurationProperties;

@NullMarked
@ConfigurationProperties(prefix = "app.notification")
public record NotificationProperties(
        String fromAddress,
        String fromName,
        String notificationsTopic,
        String ticketsTopic,
        Duration deduplicationTtl,
        boolean deduplicationEnabled) {

    public NotificationProperties {
        fromAddress = fromAddress != null ? fromAddress.trim() : "";
        fromName = (fromName != null && !fromName.isBlank()) ? fromName.trim() : "Triage Desk";
        notificationsTopic =
                (notificationsTopic != null && !notificationsTopic.isBlank())
                        ? notificationsTopic
                        : "triage-desk.command.notifications";
        ticketsTopic =
                (ticketsTopic != null && !ticketsTopic.isBlank())
                        ? ticketsTopic
                        : "triage-desk.command.tickets";
        deduplicationTtl =
                (deduplicationTtl != null
                                && !deduplicationTtl.isNegative()
                                && !deduplicationTtl.isZero())
                        ? deduplicationTtl
                        : Duration.ofHours(24);
    }
}
