package com.tigtech.misslaura.scheduling.application;

import com.tigtech.misslaura.scheduling.domain.StaffView;
import com.tigtech.misslaura.scheduling.infrastructure.StaffEntity;
import com.tigtech.misslaura.scheduling.infrastructure.StaffRepository;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class StaffService {

    private static final String DEFAULT_NAME = "Miss Laura";

    private final StaffRepository repository;
    private final BusinessSettingsService settingsService;

    public StaffService(StaffRepository repository, BusinessSettingsService settingsService) {
        this.repository = repository;
        this.settingsService = settingsService;
    }

    @Transactional(readOnly = true)
    public List<StaffView> list() {
        return repository.findAllByOrderBySortOrderAscCreatedAtAscIdAsc().stream().map(StaffEntity::toView).toList();
    }

    /** Staff names by id, for screens that show who an appointment belongs to. */
    @Transactional(readOnly = true)
    public Map<UUID, String> names() {
        Map<UUID, String> names = new HashMap<>();
        repository.findAll().forEach(s -> names.put(s.getId(), s.getName()));
        return names;
    }

    /**
     * The staff member that public booking and the owner screens use until clients can pick a person: the first
     * active one. The database migration creates her; an empty database (tests) gets her on first use.
     */
    @Transactional
    public UUID defaultStaffId() {
        return repository.findFirstByActiveTrueOrderBySortOrderAscCreatedAtAscIdAsc()
                .orElseGet(() -> {
                    StaffEntity staff = new StaffEntity();
                    staff.setName(businessName());
                    return repository.save(staff);
                })
                .getId();
    }

    /** The given staff member, or the default one when {@code staffId} is null. */
    @Transactional
    public UUID resolve(UUID staffId) {
        if (staffId == null) {
            return defaultStaffId();
        }
        if (!repository.existsById(staffId)) {
            throw ApplicationException.notFound("Staff member not found.");
        }
        return staffId;
    }

    private String businessName() {
        String name = settingsService.get().businessName();
        return name == null || name.isBlank() ? DEFAULT_NAME : name;
    }
}
