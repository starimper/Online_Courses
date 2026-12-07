package kz.kbtu.onlinecourses.catalog.infra.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import kz.kbtu.onlinecourses.catalog.domain.CourseStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "course")
public class CourseEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "teacher_id", nullable = false, updatable = false)
    private UUID teacherId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description")
    private String description;

    @Column(name = "price", nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "capacity", nullable = false)
    private int capacity;

    @Column(name = "reserved_seats", nullable = false, updatable = false)
    private int reservedSeats;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CourseStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "course", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LessonEntity> lessons = new ArrayList<>();

    protected CourseEntity() {
    }

    public CourseEntity(UUID id,
                        UUID teacherId,
                        String title,
                        String description,
                        BigDecimal price,
                        String currency,
                        int capacity,
                        int reservedSeats,
                        CourseStatus status,
                        Instant createdAt,
                        Instant updatedAt) {
        this.id = id;
        this.teacherId = teacherId;
        this.title = title;
        this.description = description;
        this.price = price;
        this.currency = currency;
        this.capacity = capacity;
        this.reservedSeats = reservedSeats;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getTeacherId() { return teacherId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public String getCurrency() { return currency; }
    public int getCapacity() { return capacity; }
    public int getReservedSeats() { return reservedSeats; }
    public CourseStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void applyEditableFields(String title,
                                    String description,
                                    BigDecimal price,
                                    String currency,
                                    int capacity,
                                    CourseStatus status,
                                    Instant updatedAt) {
        this.title = title;
        this.description = description;
        this.price = price;
        this.currency = currency;
        this.capacity = capacity;
        this.status = status;
        this.updatedAt = updatedAt;
    }
}
