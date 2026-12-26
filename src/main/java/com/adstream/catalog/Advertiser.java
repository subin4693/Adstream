package com.adstream.catalog;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "advertisers")
class Advertiser {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    UUID id;

    String name;
    String contactEmail;

    protected Advertiser() {}
}
