package za.co.kasiconnect.promotions;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class PromotionDtos {

    private PromotionDtos() {
    }

    public record SaveRequest(
            @NotBlank @Size(max = 120) String title,
            @Size(max = 500) String description,
            @NotNull Instant endsAt) {
    }

    public record PromotionView(
            UUID id,
            UUID businessId,
            String title,
            String description,
            Instant startsAt,
            Instant endsAt,
            Instant endedAt,
            Instant createdAt,
            boolean active) {
    }
}
