package za.co.kasiconnect.favourites;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.common.config.TimeConfig;
import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.discovery.DiscoveryDtos;
import za.co.kasiconnect.discovery.DiscoveryRepository;

@Service
public class FavouritesService {

    private final FavouritesRepository repository;
    private final DiscoveryRepository discovery;
    private final Clock clock;

    FavouritesService(FavouritesRepository repository, DiscoveryRepository discovery, Clock clock) {
        this.repository = repository;
        this.discovery = discovery;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<DiscoveryDtos.Card> list(CurrentUser user) {
        LocalDateTime now = LocalDateTime.now(clock.withZone(TimeConfig.BUSINESS_ZONE));
        return discovery.favourites(user.id(), now);
    }

    @Transactional(readOnly = true)
    public boolean isSaved(UUID businessId, CurrentUser user) {
        return repository.isSaved(user.id(), businessId);
    }

    @Transactional
    public void save(UUID businessId, CurrentUser user) {
        repository.lockPublishedBusiness(businessId).orElseThrow(FavouritesService::notFound);
        repository.save(user.id(), businessId, Instant.now(clock));
    }

    @Transactional
    public void remove(UUID businessId, CurrentUser user) {
        repository.remove(user.id(), businessId);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Business not found.");
    }
}
