package za.co.kasiconnect.reviews;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.reviews.ReviewDtos.OrderReview;
import za.co.kasiconnect.reviews.ReviewDtos.Submission;

@RestController
public class ReviewController {

    private final ReviewService service;

    ReviewController(ReviewService service) {
        this.service = service;
    }

    @GetMapping("/my/orders/{orderId}/review")
    OrderReview status(@PathVariable UUID orderId, @AuthenticationPrincipal Jwt jwt) {
        return service.status(orderId, CurrentUser.from(jwt));
    }

    @PostMapping("/my/orders/{orderId}/review")
    @ResponseStatus(HttpStatus.CREATED)
    OrderReview submit(@PathVariable UUID orderId, @Valid @RequestBody Submission submission,
            @AuthenticationPrincipal Jwt jwt) {
        return service.submit(orderId, submission, CurrentUser.from(jwt));
    }
}
