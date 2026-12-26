package com.adstream.catalog;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "campaign_budgets")
class Budget {
    @Id
    @Column(name = "campaign_id")
    UUID campaignId;

    long totalMicros;
    long dailyLimitMicros;
    long spentMicros;
    long reservedMicros;

    protected Budget() {}
}
