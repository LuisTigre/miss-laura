package com.tigtech.misslaura.booking.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ClientServicePriceRepository extends JpaRepository<ClientServicePriceEntity, ClientServicePriceId> {

    @Query("select p from ClientServicePriceEntity p where p.id.clientId = :clientId")
    List<ClientServicePriceEntity> findByClient(@Param("clientId") UUID clientId);

    @Modifying
    @Query("delete from ClientServicePriceEntity p where p.id.clientId = :clientId")
    void deleteByClient(@Param("clientId") UUID clientId);
}
