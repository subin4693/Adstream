package com.adstream.catalog;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface PublisherRepository extends JpaRepository<Publisher, UUID> {}
