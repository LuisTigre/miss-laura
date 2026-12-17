package com.tigtech.misslaura.booking.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClientRepository extends JpaRepository<ClientEntity, UUID> {

    Optional<ClientEntity> findFirstByPhoneOrderByCreatedAtAsc(String phone);

    Optional<ClientEntity> findFirstByEmailIgnoreCaseOrderByCreatedAtAsc(String email);

    @Query("""
            select c from ClientEntity c
            where lower(c.fullName) like lower(concat('%', :q, '%'))
               or lower(coalesce(c.email, '')) like lower(concat('%', :q, '%'))
               or coalesce(c.phone, '') like concat('%', :q, '%')
               or lower(coalesce(c.instagram, '')) like lower(concat('%', :q, '%'))
            order by c.fullName
            """)
    List<ClientEntity> search(@Param("q") String query);

    List<ClientEntity> findAllByOrderByFullNameAsc();

    /** Locks the client's row until the transaction ends: every change to her points takes this lock first. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ClientEntity c where c.id = :id")
    Optional<ClientEntity> lockById(@Param("id") UUID id);

    List<ClientEntity> findByBirthdayMonthNotNullOrderByFullNameAsc();

    boolean existsByBookingBlockedTrueAndPhone(String phone);

    boolean existsByBookingBlockedTrueAndEmailIgnoreCase(String email);

    List<ClientEntity> findByGroupIdOrderByFullNameAsc(UUID groupId);
}
