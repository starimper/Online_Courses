package kz.kbtu.onlinecourses.catalog.web;

import kz.kbtu.onlinecourses.catalog.domain.Course;
import kz.kbtu.onlinecourses.catalog.domain.CourseSummary;
import kz.kbtu.onlinecourses.catalog.domain.Lesson;
import kz.kbtu.onlinecourses.catalog.web.dto.CourseResponse;
import kz.kbtu.onlinecourses.catalog.web.dto.CourseSummaryResponse;
import kz.kbtu.onlinecourses.catalog.web.dto.LessonResponse;
import kz.kbtu.onlinecourses.catalog.web.dto.PagedResponse;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CatalogApiMapper {

    public CourseResponse toCourseResponse(Course course) {
        return new CourseResponse(
                course.id(),
                course.teacherId(),
                course.title(),
                course.description(),
                course.price().amount(),
                course.price().currency(),
                course.capacity().value(),
                course.reservedSeats(),
                course.freeSeats(),
                course.status(),
                course.createdAt(),
                course.updatedAt()
        );
    }

    public CourseSummaryResponse toSummaryResponse(CourseSummary summary) {
        return new CourseSummaryResponse(
                summary.id(),
                summary.teacherId(),
                summary.title(),
                summary.description(),
                summary.price(),
                summary.currency(),
                summary.capacity(),
                summary.reservedSeats(),
                summary.freeSeats(),
                summary.status(),
                summary.lessonCount(),
                summary.createdAt()
        );
    }

    public PagedResponse<CourseSummaryResponse> toPagedSummaryResponse(Page<CourseSummary> page) {
        List<CourseSummaryResponse> items = page.getContent().stream()
                .map(this::toSummaryResponse)
                .toList();
        return new PagedResponse<>(
                items,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    public LessonResponse toLessonResponse(Lesson lesson) {
        return new LessonResponse(
                lesson.id(),
                lesson.courseId(),
                lesson.title(),
                lesson.content(),
                lesson.position(),
                lesson.durationMinutes(),
                lesson.createdAt()
        );
    }
}
