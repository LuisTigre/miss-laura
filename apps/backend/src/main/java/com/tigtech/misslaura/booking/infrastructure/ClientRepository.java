package com.tigtech.misslaura.booking.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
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

    boolean existsByBookingBlockedTrueAndPhone(String phone);

    boolean existsByBookingBlockedTrueAndEmailIgnoreCase(String email);

    List<ClientEntity> findByGroupIdOrderByFullNameAsc(UUID groupId);
}
