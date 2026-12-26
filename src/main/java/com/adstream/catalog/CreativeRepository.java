package com.adstream.catalog;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CreativeRepository extends JpaRepository<Creative, UUID> {}
