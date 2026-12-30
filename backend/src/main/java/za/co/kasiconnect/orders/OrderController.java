package za.co.kasiconnect.orders;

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

@RestController
public class OrderController {

    private final OrderService service;

    OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping("/my/orders")
    @ResponseStatus(HttpStatus.CREATED)
    OrderDtos.OrderView create(@Valid @RequestBody OrderDtos.CreateRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.create(request, CurrentUser.from(jwt));
    }

    @GetMapping("/my/orders")
    List<OrderDtos.OrderView> customerOrders(@AuthenticationPrincipal Jwt jwt) {
        return service.customerOrders(CurrentUser.from(jwt));
    }

    @GetMapping("/my/orders/{id}")
    OrderDtos.OrderView customerOrder(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.customerOrder(id, CurrentUser.from(jwt));
    }

    @GetMapping("/my/business-orders")
    List<OrderDtos.OrderView> merchantOrders(@AuthenticationPrincipal Jwt jwt) {
        return service.merchantOrders(CurrentUser.from(jwt));
    }

    @GetMapping("/my/business-orders/{id}")
    OrderDtos.OrderView merchantOrder(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.merchantOrder(id, CurrentUser.from(jwt));
    }

    @PostMapping("/my/orders/{id}/actions")
    OrderDtos.OrderView action(@PathVariable UUID id, @Valid @RequestBody OrderDtos.ActionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.act(id, request, CurrentUser.from(jwt));
    }
}
