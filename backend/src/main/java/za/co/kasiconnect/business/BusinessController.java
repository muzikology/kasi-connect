package za.co.kasiconnect.business;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import za.co.kasiconnect.common.security.CurrentUser;

@RestController
public class BusinessController {

    private final BusinessService service;

    public BusinessController(BusinessService service) {
        this.service = service;
    }

    @GetMapping("/my/businesses")
    List<BusinessDtos.ManagedBusiness> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(caller(jwt));
    }

    @GetMapping("/my/businesses/{id}")
    BusinessDtos.ManagedBusiness get(@PathVariable("id") UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.get(id, caller(jwt));
    }

    @PostMapping("/my/businesses")
    @ResponseStatus(HttpStatus.CREATED)
    BusinessDtos.ManagedBusiness create(@Valid @RequestBody BusinessDtos.BusinessRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.create(request, caller(jwt));
    }

    @PostMapping("/agent/businesses")
    @ResponseStatus(HttpStatus.CREATED)
    BusinessDtos.ManagedBusiness createForOwner(@Valid @RequestBody BusinessDtos.AgentBusinessRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.createForOwner(request, caller(jwt));
    }

    @PutMapping("/my/businesses/{id}")
    BusinessDtos.ManagedBusiness update(@PathVariable("id") UUID id,
            @Valid @RequestBody BusinessDtos.BusinessRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.update(id, request, caller(jwt));
    }

    @DeleteMapping("/my/businesses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable("id") UUID id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, caller(jwt));
    }

    @PutMapping("/my/businesses/{id}/hours")
    BusinessDtos.ManagedBusiness hours(@PathVariable("id") UUID id,
            @Valid @RequestBody BusinessDtos.HoursRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.setHours(id, request, caller(jwt));
    }

    @PostMapping("/my/businesses/{id}/items")
    BusinessDtos.ManagedBusiness addItem(@PathVariable("id") UUID id,
            @Valid @RequestBody BusinessDtos.ItemRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.saveItem(id, null, request, caller(jwt));
    }

    @PutMapping("/my/businesses/{id}/items/{itemId}")
    BusinessDtos.ManagedBusiness updateItem(@PathVariable("id") UUID id, @PathVariable("itemId") UUID itemId,
            @Valid @RequestBody BusinessDtos.ItemRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.saveItem(id, itemId, request, caller(jwt));
    }

    @DeleteMapping("/my/businesses/{id}/items/{itemId}")
    BusinessDtos.ManagedBusiness removeItem(@PathVariable("id") UUID id, @PathVariable("itemId") UUID itemId,
            @AuthenticationPrincipal Jwt jwt) {
        return service.removeItem(id, itemId, caller(jwt));
    }

    @PostMapping(path = "/my/businesses/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    BusinessDtos.ManagedBusiness addPhoto(@PathVariable("id") UUID id, @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        return service.addPhoto(id, file.getBytes(), caller(jwt));
    }

    @DeleteMapping("/my/businesses/{id}/photos/{photoId}")
    BusinessDtos.ManagedBusiness removePhoto(@PathVariable("id") UUID id, @PathVariable("photoId") UUID photoId,
            @AuthenticationPrincipal Jwt jwt) {
        return service.removePhoto(id, photoId, caller(jwt));
    }

    @PostMapping("/my/businesses/{id}/submit")
    BusinessDtos.ManagedBusiness submit(@PathVariable("id") UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.submit(id, caller(jwt));
    }

    @PostMapping("/my/businesses/{id}/confirm")
    BusinessDtos.ManagedBusiness confirm(@PathVariable("id") UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.confirm(id, caller(jwt));
    }

    private static CurrentUser caller(Jwt jwt) {
        return CurrentUser.from(jwt);
    }
}
