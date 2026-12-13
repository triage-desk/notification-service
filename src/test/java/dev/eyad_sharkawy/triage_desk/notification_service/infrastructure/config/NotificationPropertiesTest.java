package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NotificationPropertiesTest {

    @Test
    @DisplayName("Should keep explicit valid values and trim sender fields")
    void shouldKeepExplicitValuesAndTrimSenderFields() {
        NotificationProperties properties =
                new NotificationProperties(
                        "  alerts@triage-desk.dev  ",
                        "  Triage Support  ",
                        "custom.notifications",
                        "custom.tickets",
                        Duration.ofMinutes(45),
                        false);

        assertThat(properties.fromAddress()).isEqualTo("alerts@triage-desk.dev");
        assertThat(properties.fromName()).isEqualTo("Triage Support");
        assertThat(properties.notificationsTopic()).isEqualTo("custom.notifications");
        assertThat(properties.ticketsTopic()).isEqualTo("custom.tickets");
        assertThat(properties.deduplicationTtl()).isEqualTo(Duration.ofMinutes(45));
        assertThat(properties.deduplicationEnabled()).isFalse();
    }

    @Test
    @DisplayName("Should fall back to defaults when values are null, blank, or non-positive")
    void shouldApplyDefaultsForInvalidOrMissingInputs() {
        NotificationProperties withNulls =
                new NotificationProperties(null, null, null, null, null, true);

        assertThat(withNulls.fromAddress()).isEmpty();
        assertThat(withNulls.fromName()).isEqualTo("Triage Desk");
        assertThat(withNulls.notificationsTopic()).isEqualTo("triage-desk.command.notifications");
        assertThat(withNulls.ticketsTopic()).isEqualTo("triage-desk.command.tickets");
        assertThat(withNulls.deduplicationTtl()).isEqualTo(Duration.ofHours(24));
        assertThat(withNulls.deduplicationEnabled()).isTrue();

        NotificationProperties withBlanksAndZeroDuration =
                new NotificationProperties("   ", "  ", "  ", "  ", Duration.ZERO, true);

        assertThat(withBlanksAndZeroDuration.fromAddress()).isEmpty();
        assertThat(withBlanksAndZeroDuration.fromName()).isEqualTo("Triage Desk");
        assertThat(withBlanksAndZeroDuration.notificationsTopic())
                .isEqualTo("triage-desk.command.notifications");
        assertThat(withBlanksAndZeroDuration.ticketsTopic())
                .isEqualTo("triage-desk.command.tickets");
        assertThat(withBlanksAndZeroDuration.deduplicationTtl()).isEqualTo(Duration.ofHours(24));

        NotificationProperties withNegativeDuration =
                new NotificationProperties(
                        "noreply@triage-desk.dev",
                        "Team",
                        "t1",
                        "t2",
                        Duration.ofSeconds(-5),
                        true);

        assertThat(withNegativeDuration.deduplicationTtl()).isEqualTo(Duration.ofHours(24));
    }
}
