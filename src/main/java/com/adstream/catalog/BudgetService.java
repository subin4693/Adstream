package com.adstream.catalog;

import static com.adstream.catalog.CatalogDtos.*;

import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class BudgetService {
    private final BudgetRepository repository;
    private final CampaignRepository parentRepository;

    BudgetService(BudgetRepository repository, CampaignRepository parentRepository) {
        this.repository = repository;
        this.parentRepository = parentRepository;
    }

    @Transactional
    public BudgetView create(BudgetCreate input) {
        if (!parentRepository.existsById(input.campaignId())) {
            throw CatalogException.missing("Campaign");
        }
        BudgetInput limits = input.limits();
        if (repository.insert(input.campaignId(), limits.totalMicros(), limits.dailyLimitMicros()) == 0) {
            throw CatalogException.conflict("A budget already exists for this campaign.");
        }
        return view(find(input.campaignId()));
    }

    public PageView<BudgetView> list(int page, int size) {
        return PageView.from(repository.findAll(PageRequest.of(page, size, Sort.by("campaignId")))
                .map(BudgetService::view));
    }

    public BudgetView get(UUID id) {
        return view(find(id));
    }

    @Transactional
    public BudgetView update(UUID id, BudgetInput input) {
        Budget entity = findForUpdate(id);
        if (input.totalMicros() < entity.spentMicros
                || input.totalMicros() - entity.spentMicros < entity.reservedMicros) {
            throw CatalogException.conflict("The total must cover spend and reservations.");
        }
        apply(entity, input);
        return view(entity);
    }

    @Transactional
    public void delete(UUID id) {
        Budget budget = findForUpdate(id);
        if (budget.spentMicros != 0 || budget.reservedMicros != 0) {
            throw CatalogException.conflict("A budget with spend or reservations cannot be deleted.");
        }
        repository.delete(budget);
    }

    private Budget find(UUID id) {
        return repository.findById(id).orElseThrow(() -> CatalogException.missing("Budget"));
    }

    private Budget findForUpdate(UUID id) {
        return repository.findForUpdate(id).orElseThrow(() -> CatalogException.missing("Budget"));
    }

    private static void apply(Budget entity, BudgetInput input) {
        entity.totalMicros = input.totalMicros();
        entity.dailyLimitMicros = input.dailyLimitMicros();
    }

    private static BudgetView view(Budget entity) {
        return new BudgetView(entity.campaignId, entity.totalMicros, entity.dailyLimitMicros, entity.spentMicros, entity.reservedMicros);
    }
}
