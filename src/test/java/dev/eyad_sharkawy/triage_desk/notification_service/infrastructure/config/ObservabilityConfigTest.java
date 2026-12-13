package dev.eyad_sharkawy.triage_desk.notification_service.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationPredicate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class ObservabilityConfigTest {

    private final ObservationPredicate predicate =
            new ObservabilityConfig().noActuatorObservationPredicate();

    @Test
    @DisplayName("Should return false for /actuator endpoints")
    void shouldReturnFalseForActuatorEndpoints() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/prometheus");
        ServerRequestObservationContext context =
                new ServerRequestObservationContext(request, new MockHttpServletResponse());

        assertThat(predicate.test("http.server.requests", context)).isFalse();
    }

    @Test
    @DisplayName("Should return true for non-actuator HTTP paths")
    void shouldReturnTrueForNonActuatorPaths() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/healthcheck");
        ServerRequestObservationContext context =
                new ServerRequestObservationContext(request, new MockHttpServletResponse());

        assertThat(predicate.test("http.server.requests", context)).isTrue();
    }

    @Test
    @DisplayName("Should return true when request URI is null")
    void shouldReturnTrueWhenRequestUriIsNull() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI(null);
        ServerRequestObservationContext context =
                new ServerRequestObservationContext(request, new MockHttpServletResponse());

        assertThat(predicate.test("http.server.requests", context)).isTrue();
    }

    @Test
    @DisplayName("Should return true for non-HTTP observation contexts")
    void shouldReturnTrueForNonHttpContexts() {
        Observation.Context context = new Observation.Context();

        assertThat(predicate.test("kafka.consumer", context)).isTrue();
    }
}
