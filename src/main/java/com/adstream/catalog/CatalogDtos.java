package com.adstream.catalog;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.URL;
import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CatalogDtos {
    private CatalogDtos() {}

    public record AdvertiserInput(@NotBlank @Size(max = 160) String name,
                                  @NotBlank @Email @Size(max = 254) String contactEmail) {}
    public record AdvertiserView(UUID id, String name, String contactEmail) {}

    public record PublisherInput(@NotBlank @Size(max = 160) String name,
                                 @NotBlank @Size(max = 253)
                                 @Pattern(regexp = "(?i)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?")
                                 String domain) {}
    public record PublisherView(UUID id, String name, String domain) {}

    public record CampaignInput(@NotNull UUID advertiserId,
                                @NotBlank @Size(max = 160) String name,
                                @NotNull CampaignStatus status,
                                @NotNull Instant startAt,
                                @NotNull Instant endAt,
                                @NotNull @Positive Long bidCpmMicros,
                                @Pattern(regexp = "[A-Z]{2}") String targetCountry,
                                Device targetDevice) {
        @JsonIgnore
        @AssertTrue(message = "startAt must precede endAt")
        public boolean isScheduleValid() {
            return startAt == null || endAt == null || startAt.isBefore(endAt);
        }
    }
    public record CampaignView(UUID id, UUID advertiserId, String name, CampaignStatus status,
                               Instant startAt, Instant endAt, long bidCpmMicros,
                               String targetCountry, Device targetDevice) {}

    public record CreativeInput(@NotNull UUID campaignId,
                                @NotBlank @Size(max = 160) String name,
                                @NotBlank @Size(max = 2048) @URL(regexp = "https?://[^/\\s?#]+.*") String imageUrl,
                                @NotBlank @Size(max = 2048) @URL(regexp = "https?://[^/\\s?#]+.*") String destinationUrl,
                                @NotNull @Min(1) @Max(8192) Integer width,
                                @NotNull @Min(1) @Max(8192) Integer height) {}
    public record CreativeView(UUID id, UUID campaignId, String name, String imageUrl,
                               String destinationUrl, int width, int height) {}

    public record BudgetCreate(@NotNull UUID campaignId, @NotNull @Valid BudgetInput limits) {}
    public record BudgetInput(@NotNull @Positive Long totalMicros,
                              @NotNull @Positive Long dailyLimitMicros) {
        @JsonIgnore
        @AssertTrue(message = "dailyLimitMicros must be at most totalMicros")
        public boolean isDailyLimitValid() {
            return totalMicros == null || dailyLimitMicros == null || dailyLimitMicros <= totalMicros;
        }
    }
    public record BudgetView(UUID campaignId, long totalMicros, long dailyLimitMicros,
                             long spentMicros, long reservedMicros) {}

    public record PageView<T>(List<T> items, int page, int size, long totalElements, int totalPages) {
        static <T> PageView<T> from(Page<T> result) {
            return new PageView<>(result.getContent(), result.getNumber(), result.getSize(),
                    result.getTotalElements(), result.getTotalPages());
        }
    }
}
