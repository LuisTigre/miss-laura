package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentView;
import com.tigtech.misslaura.booking.domain.ClientView;
import com.tigtech.misslaura.booking.domain.ContactDetails;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ClientService {

    private static final int MAX_RESULTS = 200;

    private final ClientRepository clients;
    private final AppointmentRepository appointments;

    public ClientService(ClientRepository clients, AppointmentRepository appointments) {
        this.clients = clients;
        this.appointments = appointments;
    }

    public record ClientDetail(ClientView client, List<AppointmentView> appointments) {
    }

    public record ClientUpdate(String fullName, String phone, String email, String instagram, String notes) {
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

    @Transactional(readOnly = true)
    public List<ClientView> search(String query) {
        String q = query == null ? "" : query.trim();
        List<ClientEntity> found = q.isEmpty() ? clients.findAllByOrderByFullNameAsc() : clients.search(q);
        return found.stream().limit(MAX_RESULTS).map(ClientEntity::toView).toList();
    }

    @Transactional(readOnly = true)
    public ClientDetail get(UUID id) {
        ClientEntity client = clients.findById(id).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        List<AppointmentView> history = appointments.findByClient(id).stream().map(AppointmentEntity::toView).toList();
        return new ClientDetail(client.toView(), history);
    }

    @Transactional
    public ClientView update(UUID id, ClientUpdate update) {
        ClientEntity client = clients.findById(id).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        String name = update.fullName() == null ? "" : update.fullName().trim();
        String phone = ContactDetails.normalizePhone(update.phone());
        String email = ContactDetails.normalizeEmail(update.email());
        if (name.isEmpty()) {
            throw ApplicationException.badRequest("Name is required.");
        }
        if (phone != null && !ContactDetails.isValidPhone(phone)) {
            throw ApplicationException.badRequest("Please enter a valid phone number.");
        }
        if (email != null && !ContactDetails.isValidEmail(email)) {
            throw ApplicationException.badRequest("Please enter a valid email address.");
        }
        client.setFullName(name);
        client.setPhone(phone);
        client.setEmail(email);
        client.setInstagram(update.instagram() == null || update.instagram().isBlank() ? null : update.instagram().trim());
        client.setNotes(update.notes() == null || update.notes().isBlank() ? null : update.notes().trim());
        return clients.save(client).toView();
    }
}
