package com.tigtech.misslaura.booking.application;

import com.tigtech.misslaura.booking.domain.AppointmentStatus;
import com.tigtech.misslaura.booking.domain.ClientView;
import com.tigtech.misslaura.booking.domain.LoyaltyEntry;
import com.tigtech.misslaura.booking.domain.LoyaltyGroupTerms;
import com.tigtech.misslaura.booking.domain.LoyaltyReason;
import com.tigtech.misslaura.booking.domain.LoyaltyRewardView;
import com.tigtech.misslaura.booking.domain.LoyaltyRules;
import com.tigtech.misslaura.booking.domain.LoyaltySettings;
import com.tigtech.misslaura.booking.domain.LoyaltyUse;
import com.tigtech.misslaura.booking.domain.RewardType;
import com.tigtech.misslaura.booking.domain.ServiceDone;
import com.tigtech.misslaura.booking.infrastructure.AppointmentEntity;
import com.tigtech.misslaura.booking.infrastructure.AppointmentRepository;
import com.tigtech.misslaura.booking.infrastructure.ClientEntity;
import com.tigtech.misslaura.booking.infrastructure.ClientRepository;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyGroupSettingEntity;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyGroupSettingRepository;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyLedgerEntity;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyLedgerRepository;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyRewardEntity;
import com.tigtech.misslaura.booking.infrastructure.LoyaltyRewardRepository;
import com.tigtech.misslaura.booking.infrastructure.LoyaltySettingsEntity;
import com.tigtech.misslaura.booking.infrastructure.LoyaltySettingsRepository;
import com.tigtech.misslaura.catalog.application.CatalogService;
import com.tigtech.misslaura.catalog.application.ClientGroupService;
import com.tigtech.misslaura.scheduling.application.BusinessSettingsService;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import com.tigtech.misslaura.shared.events.GroupDuplicated;
import com.tigtech.misslaura.shared.tenancy.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The points program. Every change to a client's points takes the lock on her client row first and checks the balance
 * after it, so two requests at once can never spend the same points twice. The ledger is only ever added to. While the
 * program is off nothing is written to the ledger and nothing about points is shown to a client.
 */
@Service
public class LoyaltyService {

    public static final String SYSTEM = "system";

    static final String OFF = "The loyalty program is turned off.";
    static final int MAX_POINTS = 1_000_000;
    static final int MAX_RECENT = 40;
    private static final Logger log = LoggerFactory.getLogger(LoyaltyService.class);

    private final LoyaltySettingsRepository settingsRepository;
    private final LoyaltyGroupSettingRepository groupSettings;
    private final LoyaltyRewardRepository rewardRepository;
    private final LoyaltyLedgerRepository ledgerRepository;
    private final ClientRepository clients;
    private final AppointmentRepository appointments;
    private final AppointmentServicesService servicesDone;
    private final ClientGroupService groups;
    private final CatalogService catalog;
    private final BusinessSettingsService business;
    private final Clock clock;
    private final TransactionTemplate transactions;

    public LoyaltyService(LoyaltySettingsRepository settingsRepository, LoyaltyGroupSettingRepository groupSettings,
                          LoyaltyRewardRepository rewardRepository, LoyaltyLedgerRepository ledgerRepository, ClientRepository clients,
                          AppointmentRepository appointments, AppointmentServicesService servicesDone, ClientGroupService groups,
                          CatalogService catalog, BusinessSettingsService business, Clock clock,
                          PlatformTransactionManager transactionManager) {
        this.settingsRepository = settingsRepository;
        this.groupSettings = groupSettings;
        this.rewardRepository = rewardRepository;
        this.ledgerRepository = ledgerRepository;
        this.clients = clients;
        this.appointments = appointments;
        this.servicesDone = servicesDone;
        this.groups = groups;
        this.catalog = catalog;
        this.business = business;
        this.clock = clock;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    // ------------------------------------------------------------------------------------------------ views

    /** Where a client stands: her points and the reward she is working towards. */
    public record Standing(long balance, RewardGoal next) {
    }

    /** The next reward and how many more points it needs. */
    public record RewardGoal(UUID rewardId, String name, int pointsCost, long pointsToGo) {
    }

    public record ClientLoyalty(boolean enabled, Standing standing, List<LoyaltyEntry> history, List<LoyaltyRewardView> affordable) {
    }

    /** What the owner can do about rewards on one appointment. {@code reason} says why not, when {@code canRedeem} is false. */
    public record AppointmentLoyalty(boolean enabled, boolean canRedeem, String reason, long balance, LoyaltyUse used,
                                     List<LoyaltyRewardView> affordable, RewardGoal next) {
    }

    public record BalanceLine(UUID clientId, String clientName, long balance) {
    }

    public record ActivityLine(long id, UUID clientId, String clientName, int points, LoyaltyReason reason, String note, String rewardName,
                               Instant createdAt, String createdBy) {
    }

    public record Overview(boolean enabled, int clientsWithPoints, long pointsOutstanding, List<BalanceLine> top, List<ActivityLine> recent) {
    }

    public record RewardCommand(String name, Integer pointsCost, RewardType type, UUID serviceId, Integer value, Boolean active, Integer sortOrder) {
    }

    public record GroupTermsLine(UUID groupId, String groupName, LoyaltyGroupTerms terms) {
    }

    // ------------------------------------------------------------------------------------------------ settings and rewards

    @Transactional
    public LoyaltySettings settings() {
        return loadSettings().toView();
    }

    @Transactional
    public boolean enabled() {
        return loadSettings().isEnabled();
    }

    @Transactional
    public LoyaltySettings updateSettings(LoyaltySettings given) {
        if (given.earnRate().signum() < 0 || given.earnRate().compareTo(BigDecimal.valueOf(MAX_POINTS)) > 0) {
            throw ApplicationException.badRequest("The earning rate is not valid.");
        }
        if (given.expireAfterMonths() != null && (given.expireAfterMonths() < 1 || given.expireAfterMonths() > 120)) {
            throw ApplicationException.badRequest("Points can expire after 1 to 120 months, or never.");
        }
        if (given.welcomePoints() < 0 || given.welcomePoints() > MAX_POINTS) {
            throw ApplicationException.badRequest("Welcome points are not valid.");
        }
        if (given.birthdayPoints() != null && (given.birthdayPoints() < 0 || given.birthdayPoints() > MAX_POINTS)) {
            throw ApplicationException.badRequest("Birthday points are not valid.");
        }
        LoyaltySettingsEntity entity = loadSettings();
        entity.apply(new LoyaltySettings(given.enabled(), given.earnMode(), given.earnRate().setScale(2, java.math.RoundingMode.HALF_UP),
                given.expireAfterMonths(), given.welcomePoints(),
                given.birthdayPoints() == null || given.birthdayPoints() == 0 ? null : given.birthdayPoints()));
        return settingsRepository.save(entity).toView();
    }

    @Transactional(readOnly = true)
    public List<GroupTermsLine> groupTerms() {
        Map<UUID, LoyaltyGroupTerms> stored = groupSettings.findAll().stream()
                .collect(Collectors.toMap(LoyaltyGroupSettingEntity::getGroupId, LoyaltyGroupSettingEntity::toView));
        return groups.list().stream()
                .map(g -> new GroupTermsLine(g.id(), g.name(), stored.getOrDefault(g.id(),
                        new LoyaltyGroupTerms(g.id(), false, BigDecimal.ONE, null, null))))
                .toList();
    }

    @Transactional
    public LoyaltyGroupTerms updateGroupTerms(UUID groupId, LoyaltyGroupTerms given) {
        groups.get(groupId);
        BigDecimal multiplier = given.multiplier().setScale(2, java.math.RoundingMode.HALF_UP);
        if (multiplier.signum() < 0 || multiplier.compareTo(BigDecimal.TEN) > 0) {
            throw ApplicationException.badRequest("The multiplier must be between 0 and 10.");
        }
        if (given.earnRate() != null && (given.earnRate().signum() < 0 || given.earnRate().compareTo(BigDecimal.valueOf(MAX_POINTS)) > 0)) {
            throw ApplicationException.badRequest("The earning rate is not valid.");
        }
        LoyaltyGroupSettingEntity entity = groupSettings.findById(groupId).orElseGet(() -> new LoyaltyGroupSettingEntity(groupId));
        entity.apply(new LoyaltyGroupTerms(groupId, given.optedOut(), multiplier, given.earnMode(),
                given.earnRate() == null ? null : given.earnRate().setScale(2, java.math.RoundingMode.HALF_UP)));
        return groupSettings.save(entity).toView();
    }

    @EventListener
    @Transactional
    void onGroupDuplicated(GroupDuplicated event) {
        groupSettings.findById(event.sourceGroupId()).ifPresent(source -> {
            LoyaltyGroupSettingEntity copy = new LoyaltyGroupSettingEntity(event.newGroupId());
            copy.apply(source.toView());
            groupSettings.save(copy);
        });
    }

    @Transactional(readOnly = true)
    public List<LoyaltyRewardView> rewards() {
        return rewardRepository.findAllByOrderBySortOrderAscPointsCostAscNameAsc().stream().map(LoyaltyRewardEntity::toView).toList();
    }

    @Transactional
    public LoyaltyRewardView createReward(RewardCommand command) {
        LoyaltyRewardEntity entity = new LoyaltyRewardEntity();
        entity.setSortOrder(rewardRepository.findAll().size());
        return save(entity, command);
    }

    @Transactional
    public LoyaltyRewardView updateReward(UUID id, RewardCommand command) {
        return save(rewardRepository.findById(id).orElseThrow(() -> ApplicationException.notFound("Reward not found.")), command);
    }

    private LoyaltyRewardView save(LoyaltyRewardEntity entity, RewardCommand c) {
        String name = c.name() == null ? "" : c.name().trim();
        if (name.isEmpty() || name.length() > 120) {
            throw ApplicationException.badRequest("Please give the reward a name (up to 120 characters).");
        }
        if (c.pointsCost() == null || c.pointsCost() < 1 || c.pointsCost() > MAX_POINTS) {
            throw ApplicationException.badRequest("The points cost must be at least 1.");
        }
        if (c.type() == null) {
            throw ApplicationException.badRequest("Please choose the kind of reward.");
        }
        UUID serviceId = null;
        Integer value = null;
        switch (c.type()) {
            case FREE_SERVICE -> {
                if (c.serviceId() == null || catalog.findById(c.serviceId()).isEmpty()) {
                    throw ApplicationException.badRequest("Please choose the service that is free.");
                }
                serviceId = c.serviceId();
            }
            case DISCOUNT_AMOUNT -> {
                if (c.value() == null || c.value() < 1 || c.value() > 100_000_000) {
                    throw ApplicationException.badRequest("Please enter the discount amount.");
                }
                value = c.value();
            }
            case DISCOUNT_PERCENT -> {
                if (c.value() == null || c.value() < 1 || c.value() > 100) {
                    throw ApplicationException.badRequest("The discount must be between 1 and 100 percent.");
                }
                value = c.value();
            }
        }
        entity.setName(name);
        entity.setPointsCost(c.pointsCost());
        entity.setType(c.type());
        entity.setServiceId(serviceId);
        entity.setValue(value);
        if (c.active() != null) {
            entity.setActive(c.active());
        }
        if (c.sortOrder() != null) {
            entity.setSortOrder(c.sortOrder());
        }
        return rewardRepository.save(entity).toView();
    }

    // ------------------------------------------------------------------------------------------------ reading points

    @Transactional(readOnly = true)
    public long balanceOf(UUID clientId) {
        return ledgerRepository.balanceOf(clientId);
    }

    /** Every client's balance, one query: for the Clients list and its points filter. */
    @Transactional(readOnly = true)
    public Map<UUID, Long> balances() {
        Map<UUID, Long> result = new HashMap<>();
        ledgerRepository.balances().forEach(b -> result.put(b.getClientId(), b.getBalance()));
        return result;
    }

    @Transactional(readOnly = true)
    public ClientLoyalty ofClient(UUID clientId) {
        clients.findById(clientId).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        List<LoyaltyEntry> entries = entriesOf(clientId);
        long balance = LoyaltyRules.balance(entries);
        List<LoyaltyRewardView> rewards = rewards();
        List<LoyaltyEntry> newestFirst = new ArrayList<>(entries);
        java.util.Collections.reverse(newestFirst);
        return new ClientLoyalty(loadSettings().isEnabled(), new Standing(balance, goal(balance, rewards).orElse(null)), newestFirst,
                LoyaltyRules.affordable(balance, rewards));
    }

    /**
     * What a client may be told about her points: nothing while the program is off, and nothing for a client of an opted-out
     * group who has no points. Callers decide whether the audience is her (her personal link, her own email).
     */
    @Transactional(readOnly = true)
    public Optional<Standing> standingForClient(UUID clientId) {
        if (!loadSettings().isEnabled()) {
            return Optional.empty();
        }
        long balance = Math.max(0, ledgerRepository.balanceOf(clientId));
        ClientEntity client = clients.findById(clientId).orElse(null);
        if (client == null) {
            return Optional.empty();
        }
        if (balance == 0 && termsOf(client.getGroupId()).optedOut()) {
            return Optional.empty();
        }
        return Optional.of(new Standing(balance, goal(balance, rewards()).orElse(null)));
    }

    /** The standing for a message about one appointment, only when the booking proved who she is (see the loyalty_visible flag). */
    @Transactional(readOnly = true)
    public Optional<Standing> standingForMessage(UUID appointmentId) {
        return appointments.findWithClient(appointmentId)
                .filter(AppointmentEntity::isLoyaltyVisible)
                .flatMap(a -> standingForClient(a.getClient().getId()));
    }

    @Transactional(readOnly = true)
    public AppointmentLoyalty ofAppointment(UUID appointmentId) {
        AppointmentEntity appointment = appointments.findWithClient(appointmentId)
                .orElseThrow(() -> ApplicationException.notFound("Appointment not found."));
        boolean enabled = loadSettings().isEnabled();
        UUID clientId = appointment.getClient().getId();
        long balance = ledgerRepository.balanceOf(clientId);
        List<LoyaltyRewardView> rewards = rewards();
        LoyaltyUse used = appointment.hasLoyaltyReward() ? appointment.toView().loyalty() : null;
        String reason = !enabled ? OFF : redeemBlockedReason(appointment).orElse(null);
        return new AppointmentLoyalty(enabled, reason == null, reason, balance, used,
                reason == null ? LoyaltyRules.affordable(balance, rewards) : List.of(), goal(balance, rewards).orElse(null));
    }

    @Transactional(readOnly = true)
    public Overview overview() {
        boolean enabled = loadSettings().isEnabled();
        Map<UUID, Long> balances = balances();
        Map<UUID, String> names = new HashMap<>();
        clients.findAllById(balances.keySet()).forEach(c -> names.put(c.getId(), c.getFullName()));
        List<BalanceLine> top = balances.entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<UUID, Long>comparingByValue().reversed())
                .limit(30)
                .map(e -> new BalanceLine(e.getKey(), names.getOrDefault(e.getKey(), "Client"), e.getValue()))
                .toList();
        long outstanding = balances.values().stream().filter(v -> v > 0).mapToLong(Long::longValue).sum();
        int withPoints = (int) balances.values().stream().filter(v -> v > 0).count();
        Map<UUID, String> rewardNames = rewardRepository.findAll().stream().collect(Collectors.toMap(LoyaltyRewardEntity::getId, LoyaltyRewardEntity::getName));
        List<LoyaltyLedgerEntity> recent = ledgerRepository.recent(PageRequest.of(0, MAX_RECENT));
        Map<UUID, String> recentNames = new HashMap<>(names);
        clients.findAllById(recent.stream().map(LoyaltyLedgerEntity::getClientId).filter(id -> !recentNames.containsKey(id)).distinct().toList())
                .forEach(c -> recentNames.put(c.getId(), c.getFullName()));
        List<ActivityLine> activity = recent.stream().map(l -> new ActivityLine(l.getId(), l.getClientId(),
                recentNames.getOrDefault(l.getClientId(), "Client"), l.getPoints(), l.getReason(), l.getNote(),
                l.getRewardId() == null ? null : rewardNames.get(l.getRewardId()), l.getCreatedAt(), l.getCreatedBy())).toList();
        return new Overview(enabled, withPoints, outstanding, top, activity);
    }

    // ------------------------------------------------------------------------------------------------ writing points

    /** The owner adds or takes away points by hand. Refused while the program is off, and when it would take the balance below zero. */
    @Transactional
    public Standing adjust(UUID clientId, int points, String note, String by) {
        requireEnabled();
        if (points == 0 || Math.abs(points) > MAX_POINTS) {
            throw ApplicationException.badRequest("Please enter a number of points other than 0.");
        }
        String reason = note == null ? "" : note.trim();
        if (reason.isEmpty() || reason.length() > 300) {
            throw ApplicationException.badRequest("Please give a short reason (up to 300 characters).");
        }
        lock(clientId);
        long balance = ledgerRepository.balanceOf(clientId);
        if (balance + points < 0) {
            throw ApplicationException.conflict("That would take the balance below zero (it is " + balance + " now).");
        }
        append(clientId, points, LoyaltyReason.MANUAL_ADJUSTMENT, null, null, reason, by, null);
        return standingNow(clientId);
    }

    /**
     * The owner marked an appointment completed: earn its points, and the welcome points on the client's first completed
     * visit. Points are earned once per completion; completing it again after a reversal earns them again.
     */
    @Transactional
    public void onCompleted(AppointmentEntity appointment) {
        if (!loadSettings().isEnabled()) {
            return;
        }
        UUID clientId = appointment.getClient().getId();
        lock(clientId);
        List<LoyaltyEntry> entries = entriesOf(clientId);
        if (!LoyaltyRules.earnedBy(entries, appointment.getId()).isEmpty()) {
            return;
        }
        LoyaltySettings settings = loadSettings().toView();
        LoyaltyGroupTerms terms = termsOf(appointment.getGroupId() != null ? appointment.getGroupId() : appointment.getClient().getGroupId());
        int earned = LoyaltyRules.pointsToEarn(settings, terms, appointment.totalCents());
        if (earned > 0) {
            append(clientId, earned, LoyaltyReason.EARNED, appointment.getId(), null, null, SYSTEM, null);
        }
        if (settings.welcomePoints() > 0 && !terms.optedOut() && !LoyaltyRules.hasWelcome(entries)
                && !appointments.hasOtherCompleted(clientId, appointment.getId())) {
            append(clientId, settings.welcomePoints(), LoyaltyReason.WELCOME, appointment.getId(), null, "Welcome points", SYSTEM, null);
        }
    }

    /**
     * An appointment left the completed state, or was cancelled or marked no-show: take back what it earned. A reward used on
     * an appointment that will not take place is given back. Writes nothing while the program is off.
     */
    @Transactional
    public void onStatusChanged(AppointmentEntity appointment, AppointmentStatus from, AppointmentStatus to) {
        if (!loadSettings().isEnabled() || appointment.getId() == null) {
            return;
        }
        boolean uncompleted = from == AppointmentStatus.COMPLETED && to != AppointmentStatus.COMPLETED;
        boolean wontHappen = to == AppointmentStatus.CANCELLED || to == AppointmentStatus.NO_SHOW;
        if (!uncompleted && !(wontHappen && appointment.hasLoyaltyReward())) {
            return;
        }
        UUID clientId = appointment.getClient().getId();
        lock(clientId);
        List<LoyaltyEntry> entries = entriesOf(clientId);
        if (uncompleted) {
            for (LoyaltyEntry line : LoyaltyRules.earnedBy(entries, appointment.getId())) {
                append(clientId, -line.points(), LoyaltyReason.REVERSED, appointment.getId(), null,
                        to == AppointmentStatus.NO_SHOW ? "Marked as no-show" : "No longer completed", SYSTEM, line.id());
            }
        }
        if (wontHappen && appointment.hasLoyaltyReward()) {
            undoRedemptionLocked(appointment, entries, SYSTEM, to == AppointmentStatus.NO_SHOW ? "Marked as no-show" : "Appointment cancelled");
        }
    }

    /**
     * Uses a reward on an appointment of a client who can afford it. The client row is locked first, so the balance read here
     * is the balance this request spends: two requests at once cannot both pass. One reward per appointment.
     */
    @Transactional
    public AppointmentServicesService.Change redeem(UUID appointmentId, UUID rewardId, String by) {
        requireEnabled();
        UUID clientId = appointments.clientIdOf(appointmentId).orElseThrow(() -> ApplicationException.notFound("Appointment not found."));
        lock(clientId);
        AppointmentEntity appointment = appointments.findWithClient(appointmentId)
                .orElseThrow(() -> ApplicationException.notFound("Appointment not found."));
        redeemBlockedReason(appointment).ifPresent(reason -> {
            throw ApplicationException.conflict(reason);
        });
        LoyaltyRewardView reward = rewardRepository.findById(rewardId).map(LoyaltyRewardEntity::toView)
                .orElseThrow(() -> ApplicationException.notFound("Reward not found."));
        if (!reward.active()) {
            throw ApplicationException.conflict("That reward is not available any more.");
        }
        List<LoyaltyEntry> entries = entriesOf(clientId);
        if (LoyaltyRules.activeRedemption(entries, appointmentId).isPresent()) {
            throw ApplicationException.conflict("A reward is already used on this appointment. Undo it first.");
        }
        long balance = LoyaltyRules.balance(entries);
        if (balance < reward.pointsCost()) {
            throw ApplicationException.conflict("Not enough points: " + reward.name() + " costs " + reward.pointsCost()
                    + " and she has " + Math.max(0, balance) + ".");
        }

        AppointmentServicesService.Change change = null;
        int serviceCents = 0;
        if (reward.type() == RewardType.FREE_SERVICE) {
            Optional<ServiceDone> existing = appointment.doneServices().stream().filter(d -> d.serviceId().equals(reward.serviceId())).findFirst();
            if (existing.isEmpty()) {
                change = servicesDone.attach(appointmentId, reward.serviceId(), null);
                existing = appointment.doneServices().stream().filter(d -> d.serviceId().equals(reward.serviceId())).findFirst();
            }
            serviceCents = existing.map(ServiceDone::priceCents).orElse(0);
        }
        int discount = LoyaltyRules.discountFor(reward, appointment.totalBeforeLoyaltyCents(), serviceCents);
        append(clientId, -reward.pointsCost(), LoyaltyReason.REDEEMED, appointmentId, rewardId, reward.name(), by, null);
        appointment.useLoyaltyReward(reward.id(), reward.name(), reward.pointsCost(), discount);
        appointments.saveAndFlush(appointment);
        return change != null ? new AppointmentServicesService.Change(appointment.toView(), change.lengthOffer())
                : new AppointmentServicesService.Change(appointment.toView(), null);
    }

    /** Gives the points of a used reward back and removes its discount, by a reversing line. */
    @Transactional
    public AppointmentServicesService.Change undoRedemption(UUID appointmentId, String by) {
        requireEnabled();
        UUID clientId = appointments.clientIdOf(appointmentId).orElseThrow(() -> ApplicationException.notFound("Appointment not found."));
        lock(clientId);
        AppointmentEntity appointment = appointments.findWithClient(appointmentId)
                .orElseThrow(() -> ApplicationException.notFound("Appointment not found."));
        if (!appointment.hasLoyaltyReward()) {
            throw ApplicationException.conflict("No reward is used on this appointment.");
        }
        undoRedemptionLocked(appointment, entriesOf(clientId), by, "Reward undone");
        return new AppointmentServicesService.Change(appointment.toView(), null);
    }

    private void undoRedemptionLocked(AppointmentEntity appointment, List<LoyaltyEntry> entries, String by, String note) {
        UUID clientId = appointment.getClient().getId();
        LoyaltyRules.activeRedemption(entries, appointment.getId()).ifPresent(line ->
                append(clientId, -line.points(), LoyaltyReason.REVERSED, appointment.getId(), line.rewardId(), note, by, line.id()));
        appointment.clearLoyaltyReward();
        appointments.saveAndFlush(appointment);
    }

    private Optional<String> redeemBlockedReason(AppointmentEntity appointment) {
        if (appointment.getStatus() != AppointmentStatus.CONFIRMED && appointment.getStatus() != AppointmentStatus.COMPLETED) {
            return Optional.of("A reward can be used on a confirmed or completed appointment.");
        }
        if (appointment.hasLoyaltyReward()) {
            return Optional.of("A reward is already used on this appointment.");
        }
        return Optional.empty();
    }

    // ------------------------------------------------------------------------------------------------ daily jobs

    /**
     * Expires points older than the configured life, oldest first. Returns how many clients lost points.
     * Each client is committed on her own, so a lock is held only for that client and one failure leaves the others done.
     */
    public int expireDue() {
        LoyaltySettings settings = loadSettings().toView();
        if (!settings.enabled() || settings.expireAfterMonths() == null) {
            return 0;
        }
        ZoneId zone = business.get().zone();
        Instant cutoff = clock.instant().atZone(zone).minusMonths(settings.expireAfterMonths()).toInstant();
        int months = settings.expireAfterMonths();
        int affected = 0;
        for (UUID clientId : ledgerRepository.clientsWithEntries()) {
            try {
                Boolean expired = transactions.execute(status -> expireOne(clientId, months, cutoff));
                if (Boolean.TRUE.equals(expired)) {
                    affected++;
                }
            } catch (RuntimeException e) {
                log.warn("Could not expire loyalty points for client {}: {}", clientId, e.toString());
            }
        }
        return affected;
    }

    private boolean expireOne(UUID clientId, int months, Instant cutoff) {
        lock(clientId);
        int expired = LoyaltyRules.expiredPoints(entriesOf(clientId), cutoff);
        if (expired <= 0) {
            return false;
        }
        append(clientId, -expired, LoyaltyReason.EXPIRED, null, null,
                "Earned more than " + months + " months ago", SYSTEM, null);
        return true;
    }

    /**
     * Gives the birthday points to clients whose birthday is today (or fell in the last few days and was missed).
     * Each client is committed on her own, so a lock is held only for that client and one failure leaves the others done.
     */
    public int awardBirthdays() {
        LoyaltySettings settings = loadSettings().toView();
        if (!settings.enabled() || settings.birthdayPoints() == null || settings.birthdayPoints() <= 0) {
            return 0;
        }
        LocalDate today = clock.instant().atZone(business.get().zone()).toLocalDate();
        int points = settings.birthdayPoints();
        int given = 0;
        for (ClientEntity candidate : clients.findByBirthdayMonthNotNullOrderByFullNameAsc()) {
            UUID clientId = candidate.getId();
            Optional<LocalDate> occurrence = LoyaltyRules.birthdayDue(candidate.getBirthdayMonth(), candidate.getBirthdayDay(), today);
            if (occurrence.isEmpty()) {
                continue;
            }
            LocalDate day = occurrence.get();
            try {
                Boolean awarded = transactions.execute(status -> awardBirthdayOne(clientId, points, day));
                if (Boolean.TRUE.equals(awarded)) {
                    given++;
                }
            } catch (RuntimeException e) {
                log.warn("Could not give birthday points to client {}: {}", clientId, e.toString());
            }
        }
        return given;
    }

    private boolean awardBirthdayOne(UUID clientId, int points, LocalDate occurrence) {
        ClientEntity client = clients.findById(clientId).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        if (termsOf(client.getGroupId()).optedOut()) {
            return false;
        }
        lock(clientId);
        if (LoyaltyRules.birthdayGiven(entriesOf(clientId), occurrence)) {
            return false;
        }
        append(clientId, points, LoyaltyReason.BIRTHDAY, null, null, LoyaltyRules.birthdayNote(occurrence), SYSTEM, null);
        return true;
    }

    /** Runs both daily jobs; a failure of one never stops the other. */
    public void runDailyJobs() {
        try {
            int expired = expireDue();
            if (expired > 0) {
                log.info("Expired loyalty points for {} client(s)", expired);
            }
        } catch (RuntimeException e) {
            log.warn("Could not expire loyalty points: {}", e.toString());
        }
        try {
            int given = awardBirthdays();
            if (given > 0) {
                log.info("Gave birthday points to {} client(s)", given);
            }
        } catch (RuntimeException e) {
            log.warn("Could not give birthday points: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------------------------------------ birthday

    /** Sets or clears (both null) the client's birthday: day and month only, owner only, used only for birthday points. */
    @Transactional
    public ClientView setBirthday(UUID clientId, Integer month, Integer day) {
        ClientEntity client = clients.findById(clientId).orElseThrow(() -> ApplicationException.notFound("Client not found."));
        if (month == null && day == null) {
            client.setBirthdayMonth(null);
            client.setBirthdayDay(null);
        } else if (month == null || day == null || !LoyaltyRules.isValidDayMonth(month, day)) {
            throw ApplicationException.badRequest("Please choose a real day and month.");
        } else {
            client.setBirthdayMonth(month);
            client.setBirthdayDay(day);
        }
        return clients.save(client).toView();
    }

    // ------------------------------------------------------------------------------------------------ helpers

    private void requireEnabled() {
        if (!loadSettings().isEnabled()) {
            throw ApplicationException.conflict(OFF);
        }
    }

    /** Takes the lock on the client's row. Everything that changes her points does this first. */
    private void lock(UUID clientId) {
        clients.lockById(clientId).orElseThrow(() -> ApplicationException.notFound("Client not found."));
    }

    private List<LoyaltyEntry> entriesOf(UUID clientId) {
        return ledgerRepository.findByClientIdOrderByIdAsc(clientId).stream().map(LoyaltyLedgerEntity::toView).toList();
    }

    private void append(UUID clientId, int points, LoyaltyReason reason, UUID appointmentId, UUID rewardId, String note, String by,
                        Long reverses) {
        ledgerRepository.saveAndFlush(new LoyaltyLedgerEntity(clientId, points, reason, appointmentId, rewardId, note, clock.instant(),
                by == null || by.isBlank() ? "owner" : by, reverses));
    }

    private Standing standingNow(UUID clientId) {
        long balance = ledgerRepository.balanceOf(clientId);
        return new Standing(balance, goal(balance, rewards()).orElse(null));
    }

    private static Optional<RewardGoal> goal(long balance, List<LoyaltyRewardView> rewards) {
        return LoyaltyRules.nextReward(balance, rewards)
                .map(r -> new RewardGoal(r.id(), r.name(), r.pointsCost(), r.pointsCost() - balance));
    }

    private LoyaltyGroupTerms termsOf(UUID groupId) {
        if (groupId == null) {
            return LoyaltyGroupTerms.NONE;
        }
        return groupSettings.findById(groupId).map(LoyaltyGroupSettingEntity::toView).orElse(LoyaltyGroupTerms.NONE);
    }

    private LoyaltySettingsEntity loadSettings() {
        return settingsRepository.findFirstBy().orElseGet(() -> TenantContext.business().isPresent() ? settingsRepository.save(new LoyaltySettingsEntity()) : new LoyaltySettingsEntity());
    }
}
