package za.co.kasiconnect.favourites;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.discovery.DiscoveryDtos;

@RestController
public class FavouritesController {

    private final FavouritesService service;

    FavouritesController(FavouritesService service) {
        this.service = service;
    }

    @GetMapping("/my/favourites")
    List<DiscoveryDtos.Card> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(CurrentUser.from(jwt));
    }

    @GetMapping("/my/favourites/{businessId}")
    boolean isSaved(@PathVariable UUID businessId, @AuthenticationPrincipal Jwt jwt) {
        return service.isSaved(businessId, CurrentUser.from(jwt));
    }

    @PutMapping("/my/favourites/{businessId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@PathVariable UUID businessId, @AuthenticationPrincipal Jwt jwt) {
        service.save(businessId, CurrentUser.from(jwt));
    }

    @DeleteMapping("/my/favourites/{businessId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable UUID businessId, @AuthenticationPrincipal Jwt jwt) {
        service.remove(businessId, CurrentUser.from(jwt));
    }
}
