package kz.kbtu.onlinecourses.enrollment.infra.catalog;

import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import kz.kbtu.onlinecourses.enrollment.app.CatalogCourseSnapshot;
import kz.kbtu.onlinecourses.enrollment.app.CatalogLookupException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CatalogClientTest {
    private MockRestServiceServer server;
    private CatalogClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://catalog");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new CatalogClient(builder.build(), Caffeine.newBuilder().expireAfterWrite(Duration.ofMinutes(10)).build(),
                CircuitBreakerRegistry.ofDefaults());
    }

    @Test
    void defaultsMissingCurrencyToKztAndUsesLastGoodSnapshotOnServerFailure() {
        UUID courseId = UUID.randomUUID();
        server.expect(requestTo("http://catalog/api/v1/courses/" + courseId)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(("{\"id\":\"%s\",\"teacherId\":\"%s\",\"title\":\"Java\",\"price\":100.00}")
                        .formatted(courseId, UUID.randomUUID()), MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://catalog/api/v1/courses/" + courseId)).andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));

        CatalogCourseSnapshot first = client.getPublishedCourse(courseId);
        CatalogCourseSnapshot fallback = client.getPublishedCourse(courseId);

        assertEquals("KZT", first.currency());
        assertEquals(first, fallback);
        server.verify();
    }

    @Test
    void catalogNotFoundIsNotReplacedByCachedFallback() {
        UUID courseId = UUID.randomUUID();
        server.expect(requestTo("http://catalog/api/v1/courses/" + courseId))
                .andRespond(withStatus(org.springframework.http.HttpStatus.NOT_FOUND));

        assertThrows(CatalogLookupException.CourseNotFound.class, () -> client.getPublishedCourse(courseId));
        server.verify();
    }

    @Test
    void unavailableCatalogWithoutAValidCachedCourseReturnsUnavailable() {
        UUID courseId = UUID.randomUUID();
        server.expect(requestTo("http://catalog/api/v1/courses/" + courseId))
                .andRespond(withStatus(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));

        assertThrows(CatalogLookupException.Unavailable.class, () -> client.getPublishedCourse(courseId));
        server.verify();
    }
}
