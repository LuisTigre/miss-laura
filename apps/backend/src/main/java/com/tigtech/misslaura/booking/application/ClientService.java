package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class ClientService {

    private final ClientRepository clients;

    public ClientService(ClientRepository clients) {
        this.clients = clients;
    }

    /**
     * A new booking belongs to the client who already has this phone number or email; otherwise a client is created.
     * Details the existing client was missing are filled in, but nothing already stored is overwritten.
     */
    @Transactional
    ClientEntity findOrCreate(String fullName, String phone, String email, String instagram) {
        Optional<ClientEntity> existing = Optional.empty();
        if (phone != null) {
            existing = clients.findFirstByPhoneOrderByCreatedAtAsc(phone);
        }
        if (existing.isEmpty() && email != null) {
            existing = clients.findFirstByEmailIgnoreCaseOrderByCreatedAtAsc(email);
        }
        ClientEntity client = existing.orElseGet(ClientEntity::new);
        if (client.getId() == null) {
            client.setFullName(fullName);
        }
        if (client.getPhone() == null) {
            client.setPhone(phone);
        }
        if (client.getEmail() == null) {
            client.setEmail(email);
        }
        if (client.getInstagram() == null) {
            client.setInstagram(instagram);
        }
        return clients.save(client);
    }
}
