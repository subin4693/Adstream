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
class AdvertiserService {
    private final AdvertiserRepository repository;

    AdvertiserService(AdvertiserRepository repository) {
        this.repository = repository;

    }

    @Transactional
    public AdvertiserView create(AdvertiserInput input) {
        Advertiser entity = new Advertiser();
        apply(entity, input);
        return view(repository.save(entity));
    }

    public PageView<AdvertiserView> list(int page, int size) {
        return PageView.from(repository.findAll(PageRequest.of(page, size, Sort.by("id")))
                .map(AdvertiserService::view));
    }

    public AdvertiserView get(UUID id) {
        return view(find(id));
    }

    @Transactional
    public AdvertiserView update(UUID id, AdvertiserInput input) {
        Advertiser entity = find(id);
        apply(entity, input);
        return view(entity);
    }

    @Transactional
    public void delete(UUID id) {
        repository.delete(find(id));
    }

    private Advertiser find(UUID id) {
        return repository.findById(id).orElseThrow(() -> CatalogException.missing("Advertiser"));
    }

    private static void apply(Advertiser entity, AdvertiserInput input) {
        entity.name = input.name().strip();
        entity.contactEmail = input.contactEmail().toLowerCase(Locale.ROOT);
    }

    private static AdvertiserView view(Advertiser entity) {
        return new AdvertiserView(entity.id, entity.name, entity.contactEmail);
    }
}
