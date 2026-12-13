package dev.eyad_sharkawy.triage_desk.notification_service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.eyad_sharkawy.triage_desk.notification_service.application.service.NotificationDispatchService;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.dedup.EmailDeduplicationStore;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.kafka.NotificationEventListener;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.mail.EmailSender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class NotificationServiceApplicationTests {

    @MockitoBean private KafkaTemplate<String, String> kafkaTemplate;
    @MockitoBean private JavaMailSender javaMailSender;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;

    @Autowired private ApplicationContext applicationContext;

    @Test
    @DisplayName("Should load Spring context and wire core notification beans")
    void contextLoads() {
        assertThat(applicationContext).isNotNull();
        assertThat(applicationContext.getBean(NotificationEventListener.class)).isNotNull();
        assertThat(applicationContext.getBean(NotificationDispatchService.class)).isNotNull();
        assertThat(applicationContext.getBean(EmailSender.class)).isNotNull();
        assertThat(applicationContext.getBean(EmailDeduplicationStore.class)).isNotNull();
        assertThat(applicationContext.getBean(CommonErrorHandler.class)).isNotNull();
        assertThat(applicationContext.getBean(ObjectMapper.class)).isNotNull();
    }
}
