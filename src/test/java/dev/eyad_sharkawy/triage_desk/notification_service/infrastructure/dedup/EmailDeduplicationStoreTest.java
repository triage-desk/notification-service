package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.dedup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.config.NotificationProperties;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class EmailDeduplicationStoreTest {

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    @DisplayName("Should acquire key via SETNX with configured TTL when deduplication is enabled")
    void shouldAcquireKeyViaSetIfAbsentWhenEnabled() {
        EmailDeduplicationStore store = new EmailDeduplicationStore(redisTemplate, props(true));
        String key = "notification:sent:onboarding:evt-1";

        when(valueOperations.setIfAbsent(key, "1", Duration.ofHours(24))).thenReturn(Boolean.TRUE);
        assertThat(store.tryAcquire(key)).isTrue();

        when(valueOperations.setIfAbsent(key, "1", Duration.ofHours(24))).thenReturn(Boolean.FALSE);
        assertThat(store.tryAcquire(key)).isFalse();

        when(valueOperations.setIfAbsent(key, "1", Duration.ofHours(24))).thenReturn(null);
        assertThat(store.tryAcquire(key)).isFalse();
    }

    @Test
    @DisplayName("Should delete key on release when deduplication is enabled")
    void shouldDeleteKeyOnReleaseWhenEnabled() {
        EmailDeduplicationStore store = new EmailDeduplicationStore(redisTemplate, props(true));
        String key = "notification:sent:ticket-created:123";

        store.release(key);

        verify(redisTemplate).delete(key);
    }

    @Test
    @DisplayName("Should bypass Redis completely when deduplication is disabled")
    void shouldBypassRedisWhenDisabled() {
        EmailDeduplicationStore store = new EmailDeduplicationStore(redisTemplate, props(false));
        String key = "notification:sent:onboarding:evt-1";

        assertThat(store.tryAcquire(key)).isTrue();
        store.release(key);

        verifyNoInteractions(redisTemplate);
    }

    private NotificationProperties props(boolean enabled) {
        return new NotificationProperties(
                "noreply@triage-desk.dev",
                "Triage Desk",
                "triage-desk.command.notifications",
                "triage-desk.command.tickets",
                Duration.ofHours(24),
                enabled);
    }
}
