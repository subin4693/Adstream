package com.adstream.catalog;

import static com.adstream.catalog.CatalogDtos.*;

import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class PublisherService {
    private final PublisherRepository repository;

    PublisherService(PublisherRepository repository) {
        this.repository = repository;

    }

    @Transactional
    public PublisherView create(PublisherInput input) {
        Publisher entity = new Publisher();
        apply(entity, input);
        return view(repository.save(entity));
    }

    public PageView<PublisherView> list(int page, int size) {
        return PageView.from(repository.findAll(PageRequest.of(page, size, Sort.by("id")))
                .map(PublisherService::view));
    }

    public PublisherView get(UUID id) {
        return view(find(id));
    }

    @Transactional
    public PublisherView update(UUID id, PublisherInput input) {
        Publisher entity = find(id);
        apply(entity, input);
        return view(entity);
    }

    @Transactional
    public void delete(UUID id) {
        repository.delete(find(id));
    }

    private Publisher find(UUID id) {
        return repository.findById(id).orElseThrow(() -> CatalogException.missing("Publisher"));
    }

    private static void apply(Publisher entity, PublisherInput input) {
        entity.name = input.name().strip();
        entity.domain = input.domain().toLowerCase(Locale.ROOT);
    }

    private static PublisherView view(Publisher entity) {
        return new PublisherView(entity.id, entity.name, entity.domain);
    }
}
