package za.co.kasiconnect.notifications;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public enum Type {
        ORDER_SUBMITTED,
        ORDER_ACCEPTED,
        ORDER_REJECTED,
        ORDER_CANCELLED,
        ORDER_EXPIRED,
        ORDER_READY,
        ORDER_COMPLETED,
        ENQUIRY_SUBMITTED
    }

    public enum RecipientRole {
        CUSTOMER,
        MERCHANT
    }

    public record NotificationView(
            UUID id,
            Type type,
            UUID orderId,
            UUID enquiryId,
            RecipientRole recipientRole,
            Instant createdAt,
            Instant readAt) {
    }

    public record Inbox(List<NotificationView> notifications, long unreadCount) {
    }
}
