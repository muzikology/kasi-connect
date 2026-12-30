package za.co.kasiconnect.enquiries;

import java.util.List;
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
import za.co.kasiconnect.enquiries.EnquiryDtos.CreateRequest;
import za.co.kasiconnect.enquiries.EnquiryDtos.EnquiryView;

@RestController
public class EnquiriesController {

    private final EnquiriesService service;

    EnquiriesController(EnquiriesService service) {
        this.service = service;
    }

    @PostMapping("/my/enquiries")
    @ResponseStatus(HttpStatus.CREATED)
    EnquiryView create(@Valid @RequestBody CreateRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.create(request, CurrentUser.from(jwt));
    }

    @GetMapping("/my/enquiries")
    List<EnquiryView> customerEnquiries(@AuthenticationPrincipal Jwt jwt) {
        return service.customerEnquiries(CurrentUser.from(jwt));
    }

    @GetMapping("/my/enquiries/{id}")
    EnquiryView customerEnquiry(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.customerEnquiry(id, CurrentUser.from(jwt));
    }

    @GetMapping("/my/business-enquiries")
    List<EnquiryView> businessEnquiries(@AuthenticationPrincipal Jwt jwt) {
        return service.businessEnquiries(CurrentUser.from(jwt));
    }

    @GetMapping("/my/business-enquiries/{id}")
    EnquiryView businessEnquiry(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.businessEnquiry(id, CurrentUser.from(jwt));
    }

    @PostMapping("/my/business-enquiries/{id}/handled")
    EnquiryView markHandled(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.markHandled(id, CurrentUser.from(jwt));
    }
}
