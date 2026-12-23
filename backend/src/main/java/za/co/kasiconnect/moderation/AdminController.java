package za.co.kasiconnect.moderation;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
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

import za.co.kasiconnect.business.BusinessDtos;
import za.co.kasiconnect.business.ListingStatus;
import za.co.kasiconnect.common.api.PageResponse;
import za.co.kasiconnect.common.audit.AuditLog;

/** Access is limited to administrators who have passed the second factor (see SecurityConfig). */
@RestController
public class AdminController {

    public record Decision(@NotBlank @Size(max = 500) String reason, Long version) {
    }

    public record Resolution(boolean upheld, @NotBlank @Size(max = 500) String note) {
    }

    public record AgentRole(@NotBlank String phone, @NotNull Boolean granted,
            @NotBlank @Size(max = 500) String reason) {
    }

    private final ModerationService moderation;
    private final AuditLog audit;

    public AdminController(ModerationService moderation, AuditLog audit) {
        this.moderation = moderation;
        this.audit = audit;
    }

    @GetMapping("/admin/businesses")
    PageResponse<BusinessDtos.ManagedBusiness> listings(
            @RequestParam(name = "status", required = false) ListingStatus status, Pageable pageable) {
        return PageResponse.from(moderation.listings(status, pageable), listing -> listing);
    }

    @GetMapping("/admin/businesses/{id}")
    BusinessDtos.ManagedBusiness listing(@PathVariable("id") UUID id) {
        return moderation.listing(id);
    }

    @PostMapping("/admin/businesses/{id}/actions/{action}")
    BusinessDtos.ManagedBusiness decide(@PathVariable("id") UUID id,
            @PathVariable("action") ModerationService.Action action, @Valid @RequestBody Decision request,
            @AuthenticationPrincipal Jwt jwt) {
        return moderation.decide(id, action, request.reason(), request.version(),
                UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/admin/reports")
    PageResponse<ModerationService.Report> reports(
            @RequestParam(name = "status", defaultValue = "OPEN") String status, Pageable pageable) {
        return PageResponse.from(moderation.reports(status, pageable), report -> report);
    }

    @PostMapping("/admin/reports/{id}/resolve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resolve(@PathVariable("id") UUID id, @Valid @RequestBody Resolution request,
            @AuthenticationPrincipal Jwt jwt) {
        moderation.resolve(id, request.upheld(), request.note(), UUID.fromString(jwt.getSubject()));
    }

    @PostMapping("/admin/users/agent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void agent(@Valid @RequestBody AgentRole request, @AuthenticationPrincipal Jwt jwt) {
        moderation.setAgent(request.phone(), request.granted(), request.reason(),
                UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/admin/audit")
    PageResponse<AuditLog.Entry> audit(Pageable pageable) {
        var page = new PageImpl<>(audit.latest(pageable.getPageSize(), pageable.getOffset()),
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()), audit.count());
        return PageResponse.from(page, entry -> entry);
    }
}
