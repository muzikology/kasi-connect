package za.co.kasiconnect.promotions;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.promotions.PromotionDtos.PromotionView;
import za.co.kasiconnect.promotions.PromotionDtos.SaveRequest;

@Service
public class PromotionService {

    private static final int MAX_ACTIVE_PER_BUSINESS = 3;
    private static final Duration MAX_DURATION = Duration.ofDays(30);

    private final PromotionRepository repository;
    private final Clock clock;

    PromotionService(PromotionRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PromotionView> list(UUID businessId, CurrentUser user) {
        requireOwner(businessId, user);
        return repository.forBusiness(businessId);
    }

    @Transactional
    public PromotionView create(UUID businessId, SaveRequest request, CurrentUser user) {
        requirePublishedOwner(businessId, user);
        Instant now = Instant.now(clock);
        validateEndTime(now, now, request.endsAt());
        if (repository.countActive(businessId, now) >= MAX_ACTIVE_PER_BUSINESS) {
            throw conflict("PROMOTION_LIMIT_REACHED", "A business can have at most three active promotions.");
        }
        UUID id = UUID.randomUUID();
        repository.insert(id, businessId, cleanTitle(request.title()), cleanDescription(request.description()),
                now, request.endsAt(), now);
        return repository.lockPromotion(id, businessId).orElseThrow(PromotionService::notFound);
    }

    @Transactional
    public PromotionView update(UUID businessId, UUID id, SaveRequest request, CurrentUser user) {
        requirePublishedOwner(businessId, user);
        PromotionView promotion = repository.lockPromotion(id, businessId).orElseThrow(PromotionService::notFound);
        Instant now = Instant.now(clock);
        if (promotion.endedAt() != null || !promotion.active()) {
            throw conflict("PROMOTION_NOT_ACTIVE", "Only an active promotion can be edited.");
        }
        validateEndTime(promotion.startsAt(), now, request.endsAt());
        repository.update(id, cleanTitle(request.title()), cleanDescription(request.description()),
                request.endsAt(), now);
        return repository.lockPromotion(id, businessId).orElseThrow(PromotionService::notFound);
    }

    @Transactional
    public PromotionView end(UUID businessId, UUID id, CurrentUser user) {
        requirePublishedOwner(businessId, user);
        PromotionView promotion = repository.lockPromotion(id, businessId).orElseThrow(PromotionService::notFound);
        if (promotion.endedAt() == null) {
            repository.end(id, Instant.now(clock));
        }
        return repository.lockPromotion(id, businessId).orElseThrow(PromotionService::notFound);
    }

    private void requirePublishedOwner(UUID businessId, CurrentUser user) {
        if (!repository.lockPublishedBusiness(businessId, user.id())) {
            throw notFound();
        }
    }

    private void requireOwner(UUID businessId, CurrentUser user) {
        if (!repository.businessExistsForOwner(businessId, user.id())) {
            throw notFound();
        }
    }

    private static void validateEndTime(Instant startsAt, Instant now, Instant endsAt) {
        if (endsAt == null || !endsAt.isAfter(now)) {
            throw badRequest("INVALID_PROMOTION_END", "Choose an end time in the future.");
        }
        if (Duration.between(startsAt, endsAt).compareTo(MAX_DURATION) > 0) {
            throw badRequest("PROMOTION_TOO_LONG", "A promotion cannot last longer than 30 days.");
        }
    }

    private static String cleanTitle(String title) {
        return title.strip();
    }

    private static String cleanDescription(String description) {
        return description == null || description.isBlank() ? null : description.strip();
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Business or promotion not found.");
    }

    private static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
