package com.adstream.catalog;

import static com.adstream.catalog.CatalogDtos.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/publishers")
class PublisherController {
    private final PublisherService service;

    PublisherController(PublisherService service) {
        this.service = service;
    }

    @PostMapping
    ResponseEntity<PublisherView> create(@Valid @RequestBody PublisherInput input) {
        PublisherView created = service.create(input);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    PageView<PublisherView> list(@RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page,
                            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(page, size);
    }

    @GetMapping("/{id}")
    PublisherView get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    PublisherView update(@PathVariable UUID id, @Valid @RequestBody PublisherInput input) {
        return service.update(id, input);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
