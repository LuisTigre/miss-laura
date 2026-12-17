package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.scheduling.domain.TimeBlockView;
import com.tigtech.misslaura.scheduling.infrastructure.TimeBlockEntity;
import com.tigtech.misslaura.scheduling.infrastructure.TimeBlockRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class TimeBlockService {

    private final TimeBlockRepository repository;

    public TimeBlockService(TimeBlockRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<TimeBlockView> overlapping(Instant from, Instant to) {
        return repository.findOverlapping(from, to).stream().map(TimeBlockEntity::toView).toList();
    }

    @Transactional
    public TimeBlockView create(Instant startAt, Instant endAt, String reason) {
        if (startAt == null || endAt == null || !endAt.isAfter(startAt)) {
            throw ApplicationException.badRequest("The end of a blocked time must be after its start.");
        }
        TimeBlockEntity entity = new TimeBlockEntity();
        entity.setStartAt(startAt);
        entity.setEndAt(endAt);
        entity.setReason(reason == null || reason.isBlank() ? null : reason.trim());
        return repository.save(entity).toView();
    }

    @Transactional
    public void delete(UUID id) {
        if (!repository.existsById(id)) {
            throw ApplicationException.notFound("Blocked time not found.");
        }
        repository.deleteById(id);
    }
}
