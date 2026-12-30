package za.co.kasiconnect.analytics;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import za.co.kasiconnect.analytics.MerchantAnalyticsDtos.MerchantAnalytics;
import za.co.kasiconnect.common.security.CurrentUser;

@RestController
class MerchantAnalyticsController {

    private final MerchantAnalyticsService service;

    MerchantAnalyticsController(MerchantAnalyticsService service) {
        this.service = service;
    }

    @GetMapping("/my/businesses/{businessId}/analytics")
    MerchantAnalytics get(@PathVariable UUID businessId,
            @RequestParam(defaultValue = "30") int periodDays,
            @AuthenticationPrincipal Jwt jwt) {
        return service.get(businessId, periodDays, CurrentUser.from(jwt));
    }
}
