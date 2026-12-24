package com.tigtech.misslaura.booking.infrastructure;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/**
 * The ledger can only be added to and read: this repository has no update or delete on purpose.
 */
public interface LoyaltyLedgerRepository extends Repository<LoyaltyLedgerEntity, Long> {

    LoyaltyLedgerEntity saveAndFlush(LoyaltyLedgerEntity entry);

    List<LoyaltyLedgerEntity> findByClientIdOrderByIdAsc(UUID clientId);

    @Query("select coalesce(sum(l.points), 0) from LoyaltyLedgerEntity l where l.clientId = :clientId")
    long balanceOf(@Param("clientId") UUID clientId);

    interface Balance {
        UUID getClientId();

        long getBalance();
    }

    @Query("select l.clientId as clientId, sum(l.points) as balance from LoyaltyLedgerEntity l group by l.clientId")
    List<Balance> balances();

    @Query("select l from LoyaltyLedgerEntity l order by l.id desc")
    List<LoyaltyLedgerEntity> recent(Pageable page);

    @Query("select distinct l.clientId from LoyaltyLedgerEntity l")
    List<UUID> clientsWithEntries();
}
