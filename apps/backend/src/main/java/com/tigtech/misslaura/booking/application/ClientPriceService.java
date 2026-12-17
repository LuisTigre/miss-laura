package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.ClientIdentity;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientServicePriceEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientServicePriceId;
import com.tigtech.misslaura.booking.infrastructure.ClientServicePriceRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.domain.OfferedService;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A client's own prices: for a service, her price beats the group's, which beats the catalog's. Her general deposit
 * rule and her per-service deposit apply the same way.
 */
@Service
public class ClientPriceService {

    private final ClientServicePriceRepository prices;
    private final ClientRepository clients;
    private final CatalogService catalog;

    public ClientPriceService(ClientServicePriceRepository prices, ClientRepository clients, CatalogService catalog) {
        this.prices = prices;
        this.clients = clients;
        this.catalog = catalog;
    }

    public record ClientPrice(UUID serviceId, int priceCents, Integer depositCents) {
    }

    @Transactional(readOnly = true)
    public List<ClientPrice> of(UUID clientId) {
        return prices.findByClient(clientId).stream()
                .map(p -> new ClientPrice(p.getId().serviceId(), p.getPriceCents(), p.getDepositCents()))
                .sorted(java.util.Comparator.comparing(p -> p.serviceId().toString()))
                .toList();
    }

    @Transactional
    public List<ClientPrice> replace(UUID clientId, List<ClientPrice> given) {
        clients.findById(clientId).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        Set<UUID> seen = new HashSet<>();
        for (ClientPrice p : given) {
            if (p.serviceId() == null || catalog.findById(p.serviceId()).isEmpty()) {
                throw ApplicationException.badRequest("Service not found.");
            }
            if (!seen.add(p.serviceId())) {
                throw ApplicationException.badRequest("A service can only be listed once.");
            }
            if (p.priceCents() < 0 || (p.depositCents() != null && p.depositCents() < 0)) {
                throw ApplicationException.badRequest("Prices cannot be negative.");
            }
        }
        prices.deleteByClient(clientId);
        prices.flush();
        for (ClientPrice p : given) {
            ClientServicePriceEntity row = new ClientServicePriceEntity(new ClientServicePriceId(clientId, p.serviceId()));
            row.setPriceCents(p.priceCents());
            row.setDepositCents(p.depositCents());
            prices.save(row);
        }
        return of(clientId);
    }

    /**
     * The service as this client gets it. Her prices and deposits apply only when she is known for certain: through
     * her personal link or when the owner books her. A client matched by the phone or email typed on a group link
     * gets the group's price and deposit, unchanged.
     */
    @Transactional(readOnly = true)
    public OfferedService apply(OfferedService offered, Optional<ClientEntity> client, ClientIdentity identity) {
        if (offered == null || client.isEmpty() || !identity.appliesClientRules()) {
            return offered;
        }
        ClientEntity c = client.get();
        Optional<ClientServicePriceEntity> own = prices.findById(new ClientServicePriceId(c.getId(), offered.service().id()));
        return offered.forClient(own.map(ClientServicePriceEntity::getPriceCents).orElse(null),
                own.map(ClientServicePriceEntity::getDepositCents).orElse(null), c.getDepositCents());
    }
}
