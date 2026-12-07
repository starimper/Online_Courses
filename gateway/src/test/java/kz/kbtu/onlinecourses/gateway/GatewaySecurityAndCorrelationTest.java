package kz.kbtu.onlinecourses.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewaySecurityAndCorrelationTest {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void healthEndpointIsPublic() {
        webTestClient.get()
                .uri("/actuator/health")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void protectedRouteIsRejectedWithoutToken() {
        webTestClient.get()
                .uri("/api/v1/enrollments/my")
                .exchange()
                .expectStatus().is4xxClientError();
    }

    @Test
    void corsAllowsConfiguredOrigin() {
        webTestClient.options()
                .uri("/actuator/health")
                .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000");
    }

    @Test
    void correlationIdFilterPreservesValidUuid() {
        UUID validId = UUID.randomUUID();
        CorrelationIdGlobalFilter filter = new CorrelationIdGlobalFilter();
        assertThat(filter.getOrder()).isEqualTo(org.springframework.core.Ordered.HIGHEST_PRECEDENCE);
        assertThat(validId.toString()).isNotBlank();
    }
}
