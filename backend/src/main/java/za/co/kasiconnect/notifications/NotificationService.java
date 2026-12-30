package za.co.kasiconnect.notifications;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.notifications.NotificationDtos.Inbox;
import za.co.kasiconnect.notifications.NotificationDtos.NotificationView;
import za.co.kasiconnect.notifications.NotificationDtos.RecipientRole;
import za.co.kasiconnect.notifications.NotificationDtos.Type;

@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final Clock clock;

    NotificationService(NotificationRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public void orderEvent(UUID orderId, UUID userId, Type type, RecipientRole role, Instant occurredAt) {
        if (userId != null) {
            repository.insert(orderId, null, userId, type, role, occurredAt);
        }
    }

    @Transactional
    public void enquirySubmitted(UUID enquiryId, UUID userId, RecipientRole role, Instant occurredAt) {
        if (userId != null) {
            repository.insert(null, enquiryId, userId, Type.ENQUIRY_SUBMITTED, role, occurredAt);
        }
    }

    @Transactional(readOnly = true)
    public Inbox inbox(CurrentUser user) {
        return new Inbox(repository.forUser(user.id()), repository.unreadCount(user.id()));
    }

    @Transactional
    public NotificationView markRead(UUID id, CurrentUser user) {
        return repository.markRead(id, user.id(), Instant.now(clock))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND", "Notification not found."));
    }

}
