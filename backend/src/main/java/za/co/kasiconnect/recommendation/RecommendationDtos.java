package za.co.kasiconnect.recommendation;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class RecommendationDtos {

    private RecommendationDtos() {
    }

    public record Submission(
            @NotNull UUID id,
            @NotBlank @Size(max = 100) String name,
            @Size(max = 1000) String description,
            @NotNull UUID categoryId,
            @NotBlank @Size(max = 80) String suburb,
            @Size(max = 20) String contactPhone,
            boolean contactPermissionGranted,
            boolean confirmPotentialDuplicates) {
    }

    public record DuplicateCandidate(UUID businessId, String name, String suburb) {
    }

    public record MyRecommendation(
            UUID id,
            String name,
            UUID categoryId,
            String suburb,
            String status,
            boolean hasPhoto,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record AdminRecommendation(
            UUID id,
            UUID submitterId,
            String name,
            String description,
            UUID categoryId,
            String categoryName,
            String suburb,
            String contactPhone,
            boolean contactPermissionGranted,
            boolean possibleDuplicate,
            boolean hasPhoto,
            UUID businessId,
            String status,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record Decision(@NotBlank @Size(max = 500) String reason) {
    }

    public record Claim(@NotBlank @Size(max = 64) String invitationCode) {
    }

    public record ClaimResult(MyRecommendation recommendation, UUID businessId) {
    }

    public record Exported(
            UUID id,
            String name,
            String description,
            UUID categoryId,
            String suburb,
            String contactPhone,
            boolean contactPermissionGranted,
            Instant contactPermissionGrantedAt,
            String status,
            Instant createdAt) {
    }
}
