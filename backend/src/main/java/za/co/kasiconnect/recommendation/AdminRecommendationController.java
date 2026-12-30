package za.co.kasiconnect.recommendation;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.data.domain.Pageable;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

@RestController
public class AdminRecommendationController {

    private final RecommendationService service;

    public AdminRecommendationController(RecommendationService service) {
        this.service = service;
    }

    @GetMapping("/admin/recommendations")
    PageResponse<RecommendationDtos.AdminRecommendation> list(
            @RequestParam(name = "status", required = false) String status, Pageable pageable) {
        return PageResponse.from(service.adminList(status, pageable), item -> item);
    }

    @PostMapping("/admin/recommendations/{id}/review")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void review(@PathVariable UUID id, @Valid @RequestBody RecommendationDtos.Decision request,
            @AuthenticationPrincipal Jwt jwt) {
        service.markUnderReview(id, request.reason(), actor(jwt));
    }

    @PostMapping("/admin/recommendations/{id}/invite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void invite(@PathVariable UUID id, @Valid @RequestBody RecommendationDtos.Decision request,
            @AuthenticationPrincipal Jwt jwt) {
        service.inviteOwner(id, request.reason(), actor(jwt));
    }

    @PostMapping("/admin/recommendations/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reject(@PathVariable UUID id, @Valid @RequestBody RecommendationDtos.Decision request,
            @AuthenticationPrincipal Jwt jwt) {
        service.reject(id, request.reason(), actor(jwt));
    }

    @GetMapping(path = "/admin/recommendations/{id}/photo", produces = MediaType.IMAGE_JPEG_VALUE)
    ResponseEntity<byte[]> photo(@PathVariable UUID id) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_JPEG)
                .body(service.adminPhoto(id));
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
