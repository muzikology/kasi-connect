package za.co.kasiconnect.analytics;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.analytics.MerchantAnalyticsDtos.MerchantAnalytics;
import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.CurrentUser;

@Service
class MerchantAnalyticsService {

    private static final Set<Integer> ALLOWED_PERIODS = Set.of(7, 30, 90);

    private final MerchantAnalyticsRepository repository;
    private final Clock clock;

    MerchantAnalyticsService(MerchantAnalyticsRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    MerchantAnalytics get(UUID businessId, int periodDays, CurrentUser user) {
        if (!ALLOWED_PERIODS.contains(periodDays)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ANALYTICS_PERIOD",
                    "Choose a 7, 30, or 90 day period.");
        }
        if (!repository.isBusinessOwner(businessId, user.id())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Business not found.");
        }
        Instant to = Instant.now(clock);
        Instant from = to.minus(Duration.ofDays(periodDays));
        return repository.aggregate(businessId, periodDays, from, to);
    }
}
