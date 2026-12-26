package com.adstream;

import static com.adstream.catalog.CatalogDtos.*;
import static org.assertj.core.api.Assertions.assertThat;

import com.adstream.catalog.CampaignStatus;
import jakarta.validation.Validation;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CatalogValidationTest {
    @Test
    void rejectsDailyLimitAboveTotal() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator().validate(new BudgetInput(100L, 101L));
            assertThat(violations).singleElement()
                    .satisfies(issue -> assertThat(issue.getPropertyPath().toString()).isEqualTo("dailyLimitValid"));
        }
    }

    @Test
    void rejectsAnEmptyCampaignWindow() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Instant start = Instant.parse("2027-01-01T00:00:00Z");
            var campaign = new CampaignInput(UUID.randomUUID(), "Test", CampaignStatus.DRAFT,
                    start, start, 4_000_000L, null, null);
            assertThat(factory.getValidator().validate(campaign)).singleElement()
                    .satisfies(issue -> assertThat(issue.getPropertyPath().toString()).isEqualTo("scheduleValid"));
        }
    }

    @Test
    void rejectsNonHttpCreativeUrls() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var creative = new CreativeInput(UUID.randomUUID(), "Banner", "file:///tmp/image.png",
                    "https://example.com", 300, 250);
            assertThat(factory.getValidator().validate(creative)).singleElement()
                    .satisfies(issue -> assertThat(issue.getPropertyPath().toString()).isEqualTo("imageUrl"));
        }
    }
}
