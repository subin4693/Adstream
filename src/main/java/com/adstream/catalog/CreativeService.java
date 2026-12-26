package com.adstream.catalog;

import static com.adstream.catalog.CatalogDtos.*;

import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class CreativeService {
    private final CreativeRepository repository;
    private final CampaignRepository parentRepository;

    CreativeService(CreativeRepository repository, CampaignRepository parentRepository) {
        this.repository = repository;
        this.parentRepository = parentRepository;
    }

    @Transactional
    public CreativeView create(CreativeInput input) {
        if (!parentRepository.existsById(input.campaignId())) {
            throw CatalogException.missing("Campaign");
        }
        Creative entity = new Creative();
        apply(entity, input);
        return view(repository.save(entity));
    }

    public PageView<CreativeView> list(int page, int size) {
        return PageView.from(repository.findAll(PageRequest.of(page, size, Sort.by("id")))
                .map(CreativeService::view));
    }

    public CreativeView get(UUID id) {
        return view(find(id));
    }

    @Transactional
    public CreativeView update(UUID id, CreativeInput input) {
        Creative entity = find(id);
        if (!entity.campaignId.equals(input.campaignId())) {
            throw CatalogException.conflict("Creative ownership cannot be changed.");
        }
        apply(entity, input);
        return view(entity);
    }

    @Transactional
    public void delete(UUID id) {
        repository.delete(find(id));
    }

    private Creative find(UUID id) {
        return repository.findById(id).orElseThrow(() -> CatalogException.missing("Creative"));
    }

    private static void apply(Creative entity, CreativeInput input) {
        entity.campaignId = input.campaignId();
        entity.name = input.name().strip();
        entity.imageUrl = input.imageUrl();
        entity.destinationUrl = input.destinationUrl();
        entity.width = input.width();
        entity.height = input.height();
    }

    private static CreativeView view(Creative entity) {
        return new CreativeView(entity.id, entity.campaignId, entity.name, entity.imageUrl, entity.destinationUrl, entity.width, entity.height);
    }
}
