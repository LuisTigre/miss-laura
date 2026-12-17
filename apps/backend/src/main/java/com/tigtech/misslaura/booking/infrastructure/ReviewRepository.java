package com.tigtech.misslaura.booking.infrastructure;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<ReviewEntity, UUID> {

    Optional<ReviewEntity> findByAppointmentId(UUID appointmentId);

    List<ReviewEntity> findByHiddenFalseOrderByCreatedAtDesc(Pageable page);

    List<ReviewEntity> findAllByOrderByCreatedAtDesc();

    @Query("select count(r) from ReviewEntity r where r.hidden = false")
    int countVisible();

    @Query("select coalesce(avg(r.rating), 0) from ReviewEntity r where r.hidden = false")
    double averageVisible();
}
