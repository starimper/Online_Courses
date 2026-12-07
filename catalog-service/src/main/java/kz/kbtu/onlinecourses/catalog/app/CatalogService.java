package kz.kbtu.onlinecourses.catalog.app;

import kz.kbtu.onlinecourses.catalog.domain.Capacity;
import kz.kbtu.onlinecourses.catalog.domain.CatalogConflictException;
import kz.kbtu.onlinecourses.catalog.domain.CatalogNotFoundException;
import kz.kbtu.onlinecourses.catalog.domain.CatalogValidationException;
import kz.kbtu.onlinecourses.catalog.domain.Course;
import kz.kbtu.onlinecourses.catalog.domain.CourseRepository;
import kz.kbtu.onlinecourses.catalog.domain.CourseStatus;
import kz.kbtu.onlinecourses.catalog.domain.CourseSummary;
import kz.kbtu.onlinecourses.catalog.domain.Lesson;
import kz.kbtu.onlinecourses.catalog.domain.Money;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class CatalogService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "price", "title");

    private final CourseRepository courseRepository;

    public CatalogService(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    @Transactional
    public Course createCourse(UUID teacherId,
                               String title,
                               String description,
                               BigDecimal price,
                               String currency,
                               int capacity) {
        Course course = Course.createDraft(
                teacherId,
                title,
                description,
                new Money(price, currency),
                new Capacity(capacity)
        );
        return courseRepository.save(course);
    }

    @Transactional(readOnly = true)
    public Page<CourseSummary> searchPublishedCourses(String query,
                                                      UUID teacherId,
                                                      BigDecimal maxPrice,
                                                      Pageable pageable) {
        if (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new CatalogValidationException("maxPrice must not be negative");
        }
        return courseRepository.searchPublished(query, teacherId, maxPrice, sanitizePageable(pageable));
    }

    @Transactional(readOnly = true)
    public Course getPublishedCourse(UUID courseId) {
        return courseRepository.findPublishedById(courseId)
                .orElseThrow(() -> new CatalogNotFoundException("Published course not found: " + courseId));
    }

    @Transactional(readOnly = true)
    public Page<CourseSummary> getTeacherCourses(UUID teacherId, Pageable pageable) {
        return courseRepository.findByTeacherId(teacherId, sanitizePageable(pageable));
    }

    @Transactional
    public Course updateCourse(UUID courseId,
                               UUID actorTeacherId,
                               String title,
                               String description,
                               BigDecimal price,
                               String currency,
                               int capacity) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new CatalogNotFoundException("Course not found: " + courseId));
        course.assertOwnedBy(actorTeacherId);
        course.updateDetails(title, description, new Money(price, currency), new Capacity(capacity));
        return courseRepository.save(course);
    }

    @Transactional
    public void publishCourse(UUID courseId, UUID actorTeacherId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new CatalogNotFoundException("Course not found: " + courseId));
        course.assertOwnedBy(actorTeacherId);
        long lessonCount = courseRepository.countLessonsByCourseId(courseId);
        course.publish(lessonCount);
        courseRepository.save(course);
    }

    @Transactional
    public Lesson addLesson(UUID courseId,
                            UUID actorTeacherId,
                            String title,
                            String content,
                            int position,
                            int durationMinutes) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new CatalogNotFoundException("Course not found: " + courseId));
        course.assertOwnedBy(actorTeacherId);
        if (courseRepository.existsLessonPosition(courseId, position)) {
            throw new CatalogConflictException("Lesson position " + position + " already exists for course " + courseId);
        }
        Lesson lesson = Lesson.create(courseId, title, content, position, durationMinutes);
        return courseRepository.saveLesson(lesson);
    }

    @Transactional(readOnly = true)
    public List<Lesson> getCourseLessons(UUID courseId, UUID optionalActorId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new CatalogNotFoundException("Course not found: " + courseId));
        if (course.status() != CourseStatus.PUBLISHED
                && (optionalActorId == null || !course.teacherId().equals(optionalActorId))) {
            throw new CatalogNotFoundException("Published course not found: " + courseId);
        }
        return courseRepository.findLessonsByCourseId(courseId);
    }

    private Pageable sanitizePageable(Pageable pageable) {
        int page = Math.max(0, pageable.getPageNumber());
        int size = Math.min(Math.max(1, pageable.getPageSize()), MAX_PAGE_SIZE);
        Sort sanitizedSort = Sort.unsorted();
        for (Sort.Order order : pageable.getSort()) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new CatalogValidationException(
                        "Unsupported sort field: " + order.getProperty() + ". Allowed: " + ALLOWED_SORT_FIELDS
                );
            }
            sanitizedSort = sanitizedSort.and(Sort.by(order));
        }
        if (sanitizedSort.isUnsorted()) {
            sanitizedSort = Sort.by(Sort.Direction.DESC, "createdAt");
        }
        return PageRequest.of(page, size, sanitizedSort);
    }
}
