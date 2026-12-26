package com.adstream.catalog;

import static com.adstream.catalog.CatalogDtos.*;

import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class CampaignService {
    private final CampaignRepository repository;
    private final AdvertiserRepository parentRepository;

    CampaignService(CampaignRepository repository, AdvertiserRepository parentRepository) {
        this.repository = repository;
        this.parentRepository = parentRepository;
    }

    @Transactional
    public CampaignView create(CampaignInput input) {
        if (!parentRepository.existsById(input.advertiserId())) {
            throw CatalogException.missing("Advertiser");
        }
        Campaign entity = new Campaign();
        apply(entity, input);
        return view(repository.save(entity));
    }

    public PageView<CampaignView> list(int page, int size) {
        return PageView.from(repository.findAll(PageRequest.of(page, size, Sort.by("id")))
                .map(CampaignService::view));
    }

    public CampaignView get(UUID id) {
        return view(find(id));
    }

    @Transactional
    public CampaignView update(UUID id, CampaignInput input) {
        Campaign entity = find(id);
        if (!entity.advertiserId.equals(input.advertiserId())) {
            throw CatalogException.conflict("Campaign ownership cannot be changed.");
        }
        apply(entity, input);
        return view(entity);
    }

    @Transactional
    public void delete(UUID id) {
        repository.delete(find(id));
    }

    private Campaign find(UUID id) {
        return repository.findById(id).orElseThrow(() -> CatalogException.missing("Campaign"));
    }

    private static void apply(Campaign entity, CampaignInput input) {
        entity.advertiserId = input.advertiserId();
        entity.name = input.name().strip();
        entity.status = input.status();
        entity.startAt = input.startAt();
        entity.endAt = input.endAt();
        entity.bidCpmMicros = input.bidCpmMicros();
        entity.targetCountry = input.targetCountry();
        entity.targetDevice = input.targetDevice();
    }

    private static CampaignView view(Campaign entity) {
        return new CampaignView(entity.id, entity.advertiserId, entity.name, entity.status, entity.startAt, entity.endAt, entity.bidCpmMicros, entity.targetCountry, entity.targetDevice);
    }
}
