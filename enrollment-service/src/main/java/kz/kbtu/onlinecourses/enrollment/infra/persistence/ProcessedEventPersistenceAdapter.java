package kz.kbtu.onlinecourses.enrollment.infra.persistence;

import kz.kbtu.onlinecourses.enrollment.app.ProcessedEventStore;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Repository
@Transactional
public class ProcessedEventPersistenceAdapter implements ProcessedEventStore {
    private final ProcessedEventRepository repository;

    public ProcessedEventPersistenceAdapter(ProcessedEventRepository repository) { this.repository = repository; }

    @Override
    @Transactional(readOnly = true)
    public boolean contains(UUID eventId) { return repository.existsById(eventId); }

    @Override
    public void record(UUID eventId, String eventType) {
        repository.save(new ProcessedEventJpaEntity(eventId, eventType, Instant.now()));
    }
}
