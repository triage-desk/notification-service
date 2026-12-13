package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.dedup;

import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.config.NotificationProperties;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@NullMarked
@RequiredArgsConstructor
public class EmailDeduplicationStore {

    private final StringRedisTemplate redisTemplate;
    private final NotificationProperties properties;

    public boolean tryAcquire(String key) {
        if (!properties.deduplicationEnabled()) {
            return true;
        }
        Boolean acquired =
                redisTemplate.opsForValue().setIfAbsent(key, "1", properties.deduplicationTtl());

        return Boolean.TRUE.equals(acquired);
    }

    public void release(String key) {
        if (properties.deduplicationEnabled()) {
            redisTemplate.delete(key);
        }
    }
}
