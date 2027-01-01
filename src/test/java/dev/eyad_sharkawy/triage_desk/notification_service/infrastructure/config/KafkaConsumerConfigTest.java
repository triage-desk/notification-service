package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.core.JsonParseException;
import dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.mail.EmailDeliveryException;
import jakarta.validation.ConstraintViolationException;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.kafka.support.SendResult;

class KafkaConsumerConfigTest {

    private KafkaTemplate<String, String> kafkaTemplate;
    private DefaultErrorHandler errorHandler;
    private Consumer<?, ?> consumer;
    private MessageListenerContainer container;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        kafkaTemplate = mock(KafkaTemplate.class);
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        CommonErrorHandler handler = new KafkaConsumerConfig().kafkaErrorHandler(kafkaTemplate);
        assertThat(handler).isInstanceOf(DefaultErrorHandler.class);
        errorHandler = (DefaultErrorHandler) handler;

        consumer = mock(Consumer.class);
        container = mock(MessageListenerContainer.class);
    }

    @SuppressWarnings("unchecked")
    @Test
    @DisplayName("Should route non-retryable exceptions directly to .dlt topic without retrying")
    void shouldRouteNonRetryableExceptionsDirectlyToDeadLetterTopic() {
        ConsumerRecord<String, String> record1 =
                new ConsumerRecord<>("triage-desk.command.notifications", 0, 1L, "k1", "{bad");
        ConsumerRecord<String, String> record2 =
                new ConsumerRecord<>("triage-desk.command.notifications", 0, 2L, "k2", "{bad");
        ConsumerRecord<String, String> record3 =
                new ConsumerRecord<>("triage-desk.command.tickets", 0, 3L, "k3", "{}");

        assertThat(
                        errorHandler.handleOne(
                                new IllegalArgumentException("Missing header"),
                                record1,
                                consumer,
                                container))
                .isTrue();
        assertThat(
                        errorHandler.handleOne(
                                new JsonParseException("Bad JSON"), record2, consumer, container))
                .isTrue();
        assertThat(
                        errorHandler.handleOne(
                                new ConstraintViolationException(Set.of()),
                                record3,
                                consumer,
                                container))
                .isTrue();

        ArgumentCaptor<ProducerRecord<String, String>> captor =
                ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate, times(3)).send(captor.capture());

        assertThat(captor.getAllValues())
                .extracting(ProducerRecord::topic)
                .containsExactly(
                        "triage-desk.command.notifications-dlt",
                        "triage-desk.command.notifications-dlt",
                        "triage-desk.command.tickets-dlt");
    }

    @Test
    @DisplayName(
            "Should not send to -dlt on first transient EmailDeliveryException when retries remain")
    void shouldNotSendToDeadLetterTopicOnFirstRetryableFailure() {
        ConsumerRecord<String, String> consumerRecord =
                new ConsumerRecord<>("triage-desk.command.notifications", 0, 10L, "k1", "{}");
        EmailDeliveryException transientFailure =
                new EmailDeliveryException("SMTP timeout", new RuntimeException());

        boolean handled =
                errorHandler.handleOne(transientFailure, consumerRecord, consumer, container);

        assertThat(handled).isFalse();
        verify(kafkaTemplate, never()).send(any(ProducerRecord.class));
    }
}
