package za.co.kasiconnect.promotions;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.promotions.PromotionDtos.PromotionView;
import za.co.kasiconnect.promotions.PromotionDtos.SaveRequest;

@RestController
class PromotionController {

    private final PromotionService service;

    PromotionController(PromotionService service) {
        this.service = service;
    }

    @GetMapping("/my/businesses/{businessId}/promotions")
    List<PromotionView> list(@PathVariable UUID businessId, @AuthenticationPrincipal Jwt jwt) {
        return service.list(businessId, CurrentUser.from(jwt));
    }

    @PostMapping("/my/businesses/{businessId}/promotions")
    @ResponseStatus(HttpStatus.CREATED)
    PromotionView create(@PathVariable UUID businessId, @Valid @RequestBody SaveRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.create(businessId, request, CurrentUser.from(jwt));
    }

    @PutMapping("/my/businesses/{businessId}/promotions/{promotionId}")
    PromotionView update(@PathVariable UUID businessId, @PathVariable UUID promotionId,
            @Valid @RequestBody SaveRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.update(businessId, promotionId, request, CurrentUser.from(jwt));
    }

    @PostMapping("/my/businesses/{businessId}/promotions/{promotionId}/end")
    PromotionView end(@PathVariable UUID businessId, @PathVariable UUID promotionId,
            @AuthenticationPrincipal Jwt jwt) {
        return service.end(businessId, promotionId, CurrentUser.from(jwt));
    }
}
