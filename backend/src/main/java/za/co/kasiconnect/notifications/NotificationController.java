package za.co.kasiconnect.notifications;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.notifications.NotificationDtos.Inbox;
import za.co.kasiconnect.notifications.NotificationDtos.NotificationView;

@RestController
public class NotificationController {

    private final NotificationService service;

    NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping("/my/notifications")
    Inbox inbox(@AuthenticationPrincipal Jwt jwt) {
        return service.inbox(CurrentUser.from(jwt));
    }

    @PostMapping("/my/notifications/{id}/read")
    NotificationView markRead(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.markRead(id, CurrentUser.from(jwt));
    }
}
