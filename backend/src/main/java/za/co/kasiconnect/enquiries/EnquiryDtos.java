package za.co.kasiconnect.enquiries;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class EnquiryDtos {

    private EnquiryDtos() {
    }

    public record CreateRequest(
            @NotNull UUID businessId,
            @NotBlank @Size(max = 2000) String message) {
    }

    public record EnquiryView(
            UUID id,
            UUID businessId,
            String businessName,
            String message,
            String status,
            Instant createdAt,
            Instant handledAt,
            String customerName,
            String customerPhone) {
    }
}
