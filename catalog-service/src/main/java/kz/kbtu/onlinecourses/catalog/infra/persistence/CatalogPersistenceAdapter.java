package kz.kbtu.onlinecourses.catalog.infra.persistence;

import kz.kbtu.onlinecourses.catalog.domain.Capacity;
import kz.kbtu.onlinecourses.catalog.domain.Course;
import kz.kbtu.onlinecourses.catalog.domain.CourseRepository;
import kz.kbtu.onlinecourses.catalog.domain.CourseStatus;
import kz.kbtu.onlinecourses.catalog.domain.CourseSummary;
import kz.kbtu.onlinecourses.catalog.domain.Lesson;
import kz.kbtu.onlinecourses.catalog.domain.Money;
import kz.kbtu.onlinecourses.catalog.domain.ReservationStatus;
import kz.kbtu.onlinecourses.catalog.domain.SeatReservation;
import kz.kbtu.onlinecourses.catalog.domain.SeatReservationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class CatalogPersistenceAdapter implements CourseRepository, SeatReservationRepository {

    private final CourseJpaRepository courseJpaRepository;
    private final LessonJpaRepository lessonJpaRepository;
    private final SeatReservationJpaRepository seatReservationJpaRepository;

    public CatalogPersistenceAdapter(CourseJpaRepository courseJpaRepository,
                                     LessonJpaRepository lessonJpaRepository,
                                     SeatReservationJpaRepository seatReservationJpaRepository) {
        this.courseJpaRepository = courseJpaRepository;
        this.lessonJpaRepository = lessonJpaRepository;
        this.seatReservationJpaRepository = seatReservationJpaRepository;
    }

    @Override
    public Course save(Course course) {
        CourseEntity entity = courseJpaRepository.findById(course.id())
                .map(existing -> {
                    existing.applyEditableFields(
                            course.title(),
                            course.description(),
                            course.price().amount(),
                            course.price().currency(),
                            course.capacity().value(),
                            course.status(),
                            course.updatedAt()
                    );
                    return existing;
                })
                .orElseGet(() -> new CourseEntity(
                        course.id(),
                        course.teacherId(),
                        course.title(),
                        course.description(),
                        course.price().amount(),
                        course.price().currency(),
                        course.capacity().value(),
                        course.reservedSeats(),
                        course.status(),
                        course.createdAt(),
                        course.updatedAt()
                ));
        CourseEntity saved = courseJpaRepository.saveAndFlush(entity);
        return toDomain(saved);
    }

    @Override
    public Optional<Course> findById(UUID id) {
        return courseJpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<Course> findPublishedById(UUID id) {
        return courseJpaRepository.findByIdAndStatus(id, CourseStatus.PUBLISHED).map(this::toDomain);
    }

    @Override
    public Page<CourseSummary> searchPublished(String query, UUID teacherId, BigDecimal maxPrice, Pageable pageable) {
        String normalizedQuery = query == null ? "" : query.trim();
        return courseJpaRepository.searchPublished(normalizedQuery, teacherId, maxPrice, pageable);
    }

    @Override
    public Page<CourseSummary> findByTeacherId(UUID teacherId, Pageable pageable) {
        return courseJpaRepository.findTeacherCourses(teacherId, pageable);
    }

    @Override
    public Lesson saveLesson(Lesson lesson) {
        CourseEntity courseRef = courseJpaRepository.getReferenceById(lesson.courseId());
        LessonEntity entity = new LessonEntity(
                lesson.id(),
                courseRef,
                lesson.title(),
                lesson.content(),
                lesson.position(),
                lesson.durationMinutes(),
                lesson.createdAt()
        );
        LessonEntity saved = lessonJpaRepository.saveAndFlush(entity);
        return toDomain(saved);
    }

    @Override
    public List<Lesson> findLessonsByCourseId(UUID courseId) {
        return lessonJpaRepository.findByCourse_IdOrderByPositionAsc(courseId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public long countLessonsByCourseId(UUID courseId) {
        return lessonJpaRepository.countByCourse_Id(courseId);
    }

    @Override
    public boolean existsLessonPosition(UUID courseId, int position) {
        return lessonJpaRepository.existsByCourse_IdAndPosition(courseId, position);
    }

    @Override
    public Optional<SeatReservation> findByEnrollmentId(UUID enrollmentId) {
        return seatReservationJpaRepository.findByEnrollmentId(enrollmentId).map(this::toDomain);
    }

    @Override
    public boolean tryReserveSeatAtomically(UUID enrollmentId, UUID courseId) {
        Optional<SeatReservationEntity> existing = seatReservationJpaRepository.findByEnrollmentId(enrollmentId);
        if (existing.isPresent()) {
            return existing.get().getStatus() == ReservationStatus.RESERVED;
        }
        int updated = courseJpaRepository.incrementReservedSeats(courseId);
        if (updated == 0) {
            return false;
        }
        Instant now = Instant.now();
        seatReservationJpaRepository.saveAndFlush(new SeatReservationEntity(
                UUID.randomUUID(),
                enrollmentId,
                courseId,
                ReservationStatus.RESERVED,
                now,
                now
        ));
        return true;
    }

    @Override
    public boolean tryReleaseSeatAtomically(UUID enrollmentId) {
        Optional<SeatReservationEntity> existing = seatReservationJpaRepository.findByEnrollmentId(enrollmentId);
        if (existing.isEmpty()) {
            return false;
        }
        int released = seatReservationJpaRepository.markReleasedIfReserved(enrollmentId);
        if (released == 0) {
            return false;
        }
        courseJpaRepository.decrementReservedSeats(existing.get().getCourseId());
        return true;
    }

    private Course toDomain(CourseEntity entity) {
        return new Course(
                entity.getId(),
                entity.getTeacherId(),
                entity.getTitle(),
                entity.getDescription(),
                new Money(entity.getPrice(), entity.getCurrency()),
                new Capacity(entity.getCapacity()),
                entity.getReservedSeats(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private Lesson toDomain(LessonEntity entity) {
        return new Lesson(
                entity.getId(),
                entity.getCourse().getId(),
                entity.getTitle(),
                entity.getContent(),
                entity.getPosition(),
                entity.getDurationMinutes(),
                entity.getCreatedAt()
        );
    }

    private SeatReservation toDomain(SeatReservationEntity entity) {
        return new SeatReservation(
                entity.getId(),
                entity.getEnrollmentId(),
                entity.getCourseId(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
