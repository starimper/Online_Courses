package kz.kbtu.onlinecourses.catalog.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CourseDomainTest {

    @Test
    void moneyRejectsNegativeAmountAndInvalidCurrency() {
        assertThatThrownBy(() -> new Money(new BigDecimal("-1.00"), "KZT"))
                .isInstanceOf(CatalogValidationException.class);
        assertThatThrownBy(() -> new Money(new BigDecimal("10.00"), "US"))
                .isInstanceOf(CatalogValidationException.class);
        assertThatThrownBy(() -> new Money(new BigDecimal("10.00"), "USD"))
                .isInstanceOf(CatalogValidationException.class)
                .hasMessageContaining("KZT");

        Money valid = new Money(new BigDecimal("19.9"), "kzt");
        assertThat(valid.amount()).isEqualByComparingTo("19.90");
        assertThat(valid.currency()).isEqualTo("KZT");
        assertThat(new Money(new BigDecimal("19.90"), null).currency()).isEqualTo("KZT");
    }

    @Test
    void capacityMustBePositive() {
        assertThatThrownBy(() -> new Capacity(0)).isInstanceOf(CatalogValidationException.class);
        assertThatThrownBy(() -> new Capacity(-5)).isInstanceOf(CatalogValidationException.class);
        assertThat(new Capacity(10).value()).isEqualTo(10);
    }

    @Test
    void publishRequiresAtLeastOneLesson() {
        Course draft = Course.createDraft(
                UUID.randomUUID(),
                "Spring Boot",
                "Desc",
                Money.kzt(new BigDecimal("25.00")),
                new Capacity(10)
        );

        assertThatThrownBy(() -> draft.publish(0))
                .isInstanceOf(CatalogConflictException.class)
                .hasMessageContaining("at least one lesson");

        draft.publish(1);
        assertThat(draft.status()).isEqualTo(CourseStatus.PUBLISHED);

        assertThatThrownBy(() -> draft.publish(1))
                .isInstanceOf(CatalogConflictException.class)
                .hasMessageContaining("already published");
    }

    @Test
    void updateCannotLowerCapacityBelowReservedSeats() {
        UUID teacherId = UUID.randomUUID();
        Course course = new Course(
                UUID.randomUUID(),
                teacherId,
                "Kafka",
                "Desc",
                Money.kzt(new BigDecimal("30.00")),
                new Capacity(10),
                5,
                CourseStatus.PUBLISHED,
                Instant.now(),
                Instant.now()
        );

        assertThat(course.freeSeats()).isEqualTo(5);

        assertThatThrownBy(() -> course.updateDetails(
                "Kafka 2", "Desc", Money.kzt(new BigDecimal("35.00")), new Capacity(4)))
                .isInstanceOf(CatalogConflictException.class);

        course.updateDetails("Kafka 2", "Desc", Money.kzt(new BigDecimal("35.00")), new Capacity(5));
        assertThat(course.capacity().value()).isEqualTo(5);
        assertThat(course.freeSeats()).isEqualTo(0);
    }

    @Test
    void assertOwnedByRejectsNonOwner() {
        UUID ownerId = UUID.randomUUID();
        Course course = Course.createDraft(ownerId, "Title", null, Money.kzt(BigDecimal.TEN), new Capacity(5));

        course.assertOwnedBy(ownerId);
        assertThatThrownBy(() -> course.assertOwnedBy(UUID.randomUUID()))
                .isInstanceOf(CatalogAccessDeniedException.class);
    }
}
