package za.co.kasiconnect.discovery;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import za.co.kasiconnect.common.error.ApiException;

/** Explicit, cached, low-volume location searches through the Nominatim service. */
@Component
public final class NominatimLocationSearch implements LocationSearch {

    private static final long MIN_REQUEST_INTERVAL_MILLIS = 1_000;
    private static final Duration CACHE_LIFETIME = Duration.ofHours(24);
    private static final int MAX_CACHE_ENTRIES = 256;

    private record NominatimResult(
            @JsonProperty("display_name") String displayName,
            String lat,
            String lon) {
    }

    private record Cached(List<Result> results, long expiresAtMillis) {
    }

    private final RestClient client;
    private final Clock clock;
    private final Map<String, Cached> cache = new LinkedHashMap<>(16, 0.75f, true) {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) {
            return size() > MAX_CACHE_ENTRIES;
        }
    };

    private long nextRequestAtMillis;

    public NominatimLocationSearch(RestClient client, Clock clock) {
        this.client = client;
        this.clock = clock;
    }

    @Override
    public synchronized List<Result> search(String query) {
        String normalized = query == null ? "" : query.strip();
        if (normalized.length() < 3 || normalized.length() > 120) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_LOCATION_QUERY",
                    "Enter a location search between 3 and 120 characters.");
        }

        long now = clock.millis();
        String key = normalized.toLowerCase(Locale.ROOT);
        Cached cached = cache.get(key);
        if (cached != null && cached.expiresAtMillis() > now) {
            return cached.results();
        }
        cache.remove(key);

        if (now < nextRequestAtMillis) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "LOCATION_SEARCH_RATE_LIMITED",
                    "Wait a moment before searching for another location.");
        }
        nextRequestAtMillis = now + MIN_REQUEST_INTERVAL_MILLIS;

        try {
            List<NominatimResult> response = client.get()
                    .uri(uri -> uri.path("/search")
                            .queryParam("q", normalized)
                            .queryParam("format", "jsonv2")
                            .queryParam("countrycodes", "za")
                            .queryParam("limit", 5)
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            List<Result> results = response == null ? List.of() : response.stream()
                    .filter(item -> item.displayName() != null && item.lat() != null && item.lon() != null)
                    .map(this::toResult)
                    .toList();
            cache.put(key, new Cached(results, now + CACHE_LIFETIME.toMillis()));
            return results;
        } catch (RestClientException error) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "LOCATION_SEARCH_UNAVAILABLE",
                    "Location search is temporarily unavailable. You can still place the pin on the map.");
        }
    }

    private Result toResult(NominatimResult item) {
        try {
            return new Result(item.displayName(), Double.parseDouble(item.lat()), Double.parseDouble(item.lon()));
        } catch (NumberFormatException error) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "LOCATION_SEARCH_INVALID_RESPONSE",
                    "Location search returned an invalid result.");
        }
    }
}
