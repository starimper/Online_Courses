package kz.kbtu.onlinecourses.enrollment.infra.catalog;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import kz.kbtu.onlinecourses.enrollment.app.CatalogCoursePort;
import kz.kbtu.onlinecourses.enrollment.app.CatalogCourseSnapshot;
import kz.kbtu.onlinecourses.enrollment.app.CatalogLookupException;
import kz.kbtu.onlinecourses.enrollment.app.CatalogLessonSnapshot;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.UUID;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

@Component
public class CatalogClient implements CatalogCoursePort {
    private final RestClient restClient;
    private final com.github.benmanes.caffeine.cache.Cache<UUID, CatalogCourseSnapshot> cache;
    private final CircuitBreaker breaker;

    public CatalogClient(RestClient catalogRestClient,
                         com.github.benmanes.caffeine.cache.Cache<UUID, CatalogCourseSnapshot> lastKnownPublishedCourses,
                         CircuitBreakerRegistry registry) {
        this.restClient = catalogRestClient;
        this.cache = lastKnownPublishedCourses;
        this.breaker = registry.circuitBreaker("catalogCourse");
    }

    public CatalogCourseSnapshot getPublishedCourse(UUID courseId) {
        Supplier<CatalogCourseSnapshot> lookup = () -> validate(courseId,
                restClient.get().uri("/api/v1/courses/{id}", courseId)
                        .header("X-Correlation-Id", correlationId())
                        .retrieve().body(CatalogCourseSnapshot.class));
        try {
            CatalogCourseSnapshot course = breaker.executeSupplier(lookup);
            cache.put(courseId, course);
            return course;
        } catch (HttpClientErrorException.NotFound notFound) {
            throw new CatalogLookupException.CourseNotFound();
        } catch (CallNotPermittedException | org.springframework.web.client.ResourceAccessException unavailable) {
            return fallback(courseId);
        } catch (HttpClientErrorException.Conflict conflict) {
            throw new CatalogLookupException.Conflict();
        } catch (HttpClientErrorException otherClientError) {
            return fallback(courseId);
        } catch (org.springframework.web.client.HttpServerErrorException serverError) {
            return fallback(courseId);
        } catch (CatalogLookupException.Unavailable invalidCatalogResponse) {
            return fallback(courseId);
        }
    }

    @Override
    public List<CatalogLessonSnapshot> getPublishedLessons(UUID courseId) {
        try {
            CatalogLessonSnapshot[] lessons = restClient.get()
                    .uri("/api/v1/courses/{id}/lessons", courseId)
                    .header("X-Correlation-Id", correlationId())
                    .retrieve().body(CatalogLessonSnapshot[].class);
            return lessons == null ? List.of() : Arrays.stream(lessons).filter(lesson -> lesson != null && lesson.id() != null).toList();
        } catch (HttpClientErrorException.NotFound notFound) {
            throw new CatalogLookupException.CourseNotFound();
        } catch (org.springframework.web.client.RestClientException unavailable) {
            throw new CatalogLookupException.Unavailable();
        }
    }

    private CatalogCourseSnapshot validate(UUID requestedId, CatalogCourseSnapshot course) {
        if (course == null || course.id() == null || !requestedId.equals(course.id()) || course.teacherId() == null
                || course.title() == null || course.title().isBlank() || course.price() == null
                || course.price().signum() < 0) {
            throw new CatalogLookupException.Unavailable();
        }
        CatalogCourseSnapshot snapshot = course.currency() == null || course.currency().isBlank()
                ? new CatalogCourseSnapshot(course.id(), course.teacherId(), course.title(), course.price(), "KZT") : course;
        if (!snapshot.currency().matches("[A-Z]{3}")) throw new CatalogLookupException.Unavailable();
        return snapshot;
    }

    private CatalogCourseSnapshot fallback(UUID courseId) {
        CatalogCourseSnapshot known = cache.getIfPresent(courseId);
        if (known == null) throw new CatalogLookupException.Unavailable();
        return known;
    }

    private String correlationId() {
        String value = MDC.get("correlationId");
        if (value == null) return UUID.randomUUID().toString();
        try { return UUID.fromString(value).toString(); }
        catch (IllegalArgumentException ignored) { return UUID.randomUUID().toString(); }
    }
}
