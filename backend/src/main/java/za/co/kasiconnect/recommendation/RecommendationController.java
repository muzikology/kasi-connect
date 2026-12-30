package za.co.kasiconnect.recommendation;

import java.io.IOException;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import za.co.kasiconnect.common.security.CurrentUser;

@RestController
public class RecommendationController {

    private final RecommendationService service;

    public RecommendationController(RecommendationService service) {
        this.service = service;
    }

    @GetMapping("/my/recommendations/duplicates")
    List<RecommendationDtos.DuplicateCandidate> duplicates(
            @RequestParam("name") @NotBlank @Size(max = 100) String name,
            @RequestParam("suburb") @NotBlank @Size(max = 80) String suburb) {
        return service.duplicates(name, suburb);
    }

    @GetMapping("/my/recommendations")
    List<RecommendationDtos.MyRecommendation> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(CurrentUser.from(jwt));
    }

    @PostMapping(path = "/my/recommendations", consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    RecommendationDtos.MyRecommendation submit(
            @Valid @RequestPart("request") RecommendationDtos.Submission request,
            @RequestPart(name = "file", required = false) MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        return service.submit(request, file, CurrentUser.from(jwt));
    }

    @PostMapping("/my/recommendations/claim")
    RecommendationDtos.ClaimResult claim(
            @Valid @RequestBody RecommendationDtos.Claim request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.claim(request.invitationCode(), CurrentUser.from(jwt));
    }
}
