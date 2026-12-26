package com.adstream.catalog;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "creatives")
class Creative {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    UUID id;

    UUID campaignId;
    String name;
    String imageUrl;
    String destinationUrl;
    int width;
    int height;

    protected Creative() {}
}
