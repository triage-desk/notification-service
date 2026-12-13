package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.mail;

import org.jspecify.annotations.NullMarked;

@NullMarked
public class EmailDeliveryException extends RuntimeException {
    public EmailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
