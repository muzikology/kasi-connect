package za.co.kasiconnect.moderation;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import za.co.kasiconnect.common.api.PageResponse;
import za.co.kasiconnect.reviews.ReviewDtos.Decision;
import za.co.kasiconnect.reviews.ReviewModerationService;

@RestController
public class ReviewAdminController {

    private final ReviewModerationService service;

    public ReviewAdminController(ReviewModerationService service) {
        this.service = service;
    }

    @GetMapping("/admin/reviews")
    PageResponse<za.co.kasiconnect.reviews.ReviewDtos.AdminReview> pending(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "50") @Min(1) @Max(50) int size) {
        Page<za.co.kasiconnect.reviews.ReviewDtos.AdminReview> reviews = service.pending(page, size);
        return PageResponse.from(reviews, review -> review);
    }

    @PostMapping("/admin/reviews/{id}/actions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void decide(@PathVariable UUID id, @Valid @RequestBody Decision request,
            @AuthenticationPrincipal Jwt jwt) {
        service.decide(id, request, UUID.fromString(jwt.getSubject()));
    }
}
