package com.tigtech.misslaura.scheduling.infrastructure;

import org.hibernate.annotations.TenantId;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** A Default slot that a group does not offer. No row means the group offers the slot. */
@Entity
@Table(name = "group_slot_rule", uniqueConstraints = @UniqueConstraint(columnNames = {"group_id", "slot_id"}))
@Getter
@Setter
@NoArgsConstructor
public class GroupSlotRuleEntity {

    /** The business this row belongs to; Hibernate sets it on insert and scopes every query by it. */
    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "slot_id", nullable = false)
    private UUID slotId;

    /** Always false in practice: a row marks a Default slot the group does not offer. */
    @Column(nullable = false)
    private boolean enabled = true;
}
