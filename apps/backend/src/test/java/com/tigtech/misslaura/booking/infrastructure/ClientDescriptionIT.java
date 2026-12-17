package com.tigtech.misslaura.booking.infrastructure;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ClientDescriptionIT {

    @Autowired
    ClientRepository clients;
    @Autowired
    ClientDescriptionRepository descriptions;
    @Autowired
    EntityManager em;

    private ClientEntity client(String name) {
        ClientEntity client = new ClientEntity();
        client.setFullName(name);
        return client;
    }

    @Test
    void aClientHasNoDescriptionUntilOneIsLinked() {
        ClientEntity saved = clients.saveAndFlush(client("Anna"));
        em.clear();

        assertThat(clients.findById(saved.getId()).orElseThrow().getDescription()).isNull();
    }

    @Test
    void aClientCanPointAtADescriptionStoredInItsOwnTable() {
        ClientDescriptionEntity description = new ClientDescriptionEntity();
        description.setDescription("Prefers morning appointments; sensitive scalp.");
        description = descriptions.save(description);

        ClientEntity client = client("Beata");
        client.setDescription(description);
        ClientEntity saved = clients.saveAndFlush(client);
        em.clear();

        ClientEntity reloaded = clients.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getDescription().getId()).isEqualTo(description.getId());
        assertThat(reloaded.getDescription().getDescription()).isEqualTo("Prefers morning appointments; sensitive scalp.");
        assertThat(descriptions.count()).isEqualTo(1);
    }
}
