package com.tigtech.misslaura.catalog.infrastructure;

import com.tigtech.misslaura.catalog.domain.GroupServiceView;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "group_service")
@Getter
@Setter
@NoArgsConstructor
public class GroupServiceEntity {

    @EmbeddedId
    private GroupServiceId id;

    @Column(name = "price_cents")
    private Integer priceCents;

    @Column(name = "deposit_cents")
    private Integer depositCents;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public GroupServiceEntity(GroupServiceId id) {
        this.id = id;
    }

    public GroupServiceView toView() {
        return new GroupServiceView(id.groupId(), id.serviceId(), priceCents, depositCents, sortOrder);
    }
}
