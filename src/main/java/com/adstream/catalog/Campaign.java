package com.adstream.catalog;

import jakarta.persistence.*;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "campaigns")
class Campaign {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    UUID id;

    UUID advertiserId;
    String name;
    @Enumerated(EnumType.STRING)
    CampaignStatus status;
    Instant startAt;
    Instant endAt;
    long bidCpmMicros;
    String targetCountry;
    @Enumerated(EnumType.STRING)
    Device targetDevice;

    protected Campaign() {}
}
