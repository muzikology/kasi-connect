package za.co.kasiconnect.business;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class BusinessDtos {

    private BusinessDtos() {
    }

    /** {@code id} is chosen by the client on create so that a retry does not make a second listing. */
    public record BusinessRequest(
            UUID id,
            @NotBlank @Size(max = 100) String name,
            @Size(max = 1000) String description,
            @Size(max = 20) String phone,
            @Size(max = 20) String whatsapp,
            @NotNull @Size(max = 5) Set<UUID> categoryIds,
            boolean offersDelivery,
            boolean offersCollection,
            boolean homeBased,
            @Valid LocationRequest location) {
    }

    public record AgentBusinessRequest(
            @NotBlank @Size(max = 20) String ownerPhone,
            @NotNull @Valid BusinessRequest business) {
    }

    public record LocationRequest(
            @DecimalMin("-35") @DecimalMax("-22") Double latitude,
            @DecimalMin("16") @DecimalMax("33") Double longitude,
            @Size(max = 80) String suburb,
            @Size(max = 200) String landmark,
            @Size(max = 200) String streetAddress) {
    }

    public record HoursEntry(@Min(1) @Max(7) int day, @NotNull LocalTime opens, @NotNull LocalTime closes) {
    }

    public record HoursRequest(@NotNull @Size(max = 21) List<@Valid @NotNull HoursEntry> hours) {
    }

    public record ItemRequest(
            UUID id,
            @NotNull CatalogueItem.Type type,
            @NotBlank @Size(max = 100) String name,
            @Size(max = 500) String description,
            @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal price,
            boolean available) {
    }

    public record ItemView(UUID id, CatalogueItem.Type type, String name, String description, BigDecimal price,
            String currency, boolean available) {
    }

    public record PhotoView(UUID id, boolean pending) {
    }

    public record LocationView(Double latitude, Double longitude, String suburb, String landmark,
            String streetAddress) {
    }

    /** Full view for the owner, the assisting agent and administrators. */
    public record ManagedBusiness(
            UUID id,
            String name,
            String description,
            String phone,
            String whatsapp,
            String ownerPhone,
            ListingStatus status,
            String statusReason,
            boolean offersDelivery,
            boolean offersCollection,
            boolean homeBased,
            Set<UUID> categoryIds,
            String pendingName,
            Set<UUID> pendingCategoryIds,
            boolean hasPendingChanges,
            LocationView location,
            List<HoursEntry> hours,
            List<ItemView> items,
            List<PhotoView> photos,
            boolean phoneVerified,
            boolean identityVerified,
            boolean agentAssisted,
            boolean confirmationDue,
            List<String> missingToSubmit,
            Instant updatedAt,
            Long version) {
    }
}
