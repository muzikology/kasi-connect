package za.co.kasiconnect.orders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class OrderDtos {

    private OrderDtos() {
    }

    public enum Fulfillment {
        DELIVERY, COLLECTION
    }

    public enum Action {
        ACCEPT, REJECT, CANCEL, READY, COMPLETE
    }

    public record ItemRequest(@NotNull UUID itemId, @Min(1) @Max(99) int quantity) {
    }

    public record CreateRequest(
            @NotNull UUID id,
            @NotNull UUID businessId,
            @NotNull Fulfillment fulfillment,
            @NotEmpty @Size(max = 20) List<@Valid ItemRequest> items) {
    }

    public record ActionRequest(@NotNull Action action, @Size(max = 500) String reason) {
    }

    public record ItemView(UUID id, String name, int quantity, BigDecimal unitPrice, String currency) {
    }

    public record StatusEvent(String fromStatus, String toStatus, String actorType, String reason, Instant createdAt) {
    }

    public record OrderView(
            UUID id,
            UUID businessId,
            String businessName,
            String status,
            Fulfillment fulfillment,
            Instant expiresAt,
            Instant createdAt,
            List<ItemView> items,
            List<StatusEvent> history,
            String customerName,
            String customerPhone) {
    }
}
