package com.adstream.catalog;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "publishers")
class Publisher {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    UUID id;

    String name;
    String domain;

    protected Publisher() {}
}
