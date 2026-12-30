package za.co.kasiconnect.orders;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.common.config.TimeConfig;
import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.notifications.NotificationDtos.RecipientRole;
import za.co.kasiconnect.notifications.NotificationDtos.Type;
import za.co.kasiconnect.notifications.NotificationService;
import za.co.kasiconnect.orders.OrderDtos.Action;
import za.co.kasiconnect.orders.OrderDtos.ActionRequest;
import za.co.kasiconnect.orders.OrderDtos.CreateRequest;
import za.co.kasiconnect.orders.OrderDtos.Fulfillment;
import za.co.kasiconnect.orders.OrderDtos.ItemRequest;
import za.co.kasiconnect.orders.OrderDtos.ItemView;
import za.co.kasiconnect.orders.OrderDtos.OrderView;
import za.co.kasiconnect.orders.OrderDtos.StatusEvent;
import za.co.kasiconnect.orders.OrderRepository.BusinessForOrder;
import za.co.kasiconnect.orders.OrderRepository.CustomerContact;
import za.co.kasiconnect.orders.OrderRepository.ItemForOrder;
import za.co.kasiconnect.orders.OrderRepository.OrderRow;

@Service
public class OrderService {

    private static final int MAX_EXPIRY_BATCH = 100;
    private static final Duration MIN_EXPIRY = Duration.ofMinutes(1);
    private static final Duration MAX_EXPIRY = Duration.ofHours(24);

    private final OrderRepository repository;
    private final NotificationService notifications;
    private final Clock clock;
    private final Duration expiresAfter;

    OrderService(
            OrderRepository repository,
            NotificationService notifications,
            Clock clock,
            @Value("${app.orders.expires-after:PT15M}") Duration expiresAfter) {
        this.repository = repository;
        this.notifications = notifications;
        this.clock = clock;
        this.expiresAfter = expiresAfter;
        if (expiresAfter.compareTo(MIN_EXPIRY) < 0 || expiresAfter.compareTo(MAX_EXPIRY) > 0) {
            throw new IllegalArgumentException("app.orders.expires-after must be between PT1M and PT24H");
        }
    }

    @Transactional
    public OrderView create(CreateRequest request, CurrentUser user) {
        String requestHash = requestHash(request);
        var existing = repository.find(request.id());
        if (existing.isPresent()) {
            return replay(existing.get(), requestHash, user);
        }

        BusinessForOrder business = repository.lockBusiness(request.businessId()).orElseThrow(OrderService::notFound);
        existing = repository.find(request.id());
        if (existing.isPresent()) {
            return replay(existing.get(), requestHash, user);
        }
        if (!"PUBLISHED".equals(business.status())) {
            throw notFound();
        }
        if (user.id().equals(business.ownerId())) {
            throw badRequest("OWN_BUSINESS_ORDER", "You cannot order from your own business.");
        }
        if (!isOpen(business.id())) {
            throw conflict("BUSINESS_CLOSED", "Orders can only be submitted while the business is open.");
        }
        if (request.fulfillment() == Fulfillment.DELIVERY && !business.offersDelivery()) {
            throw badRequest("DELIVERY_UNAVAILABLE", "This business does not offer delivery.");
        }
        if (request.fulfillment() == Fulfillment.COLLECTION && !business.offersCollection()) {
            throw badRequest("COLLECTION_UNAVAILABLE", "This business does not offer collection.");
        }
        if (request.items().stream().map(ItemRequest::itemId).distinct().count() != request.items().size()) {
            throw badRequest("DUPLICATE_ORDER_ITEM", "Include each catalogue item only once.");
        }

        Map<UUID, ItemForOrder> itemsById = repository.items(
                        business.id(), request.items().stream().map(ItemRequest::itemId).toList())
                .stream()
                .collect(java.util.stream.Collectors.toMap(ItemForOrder::id, item -> item));
        if (itemsById.size() != request.items().size()) {
            throw badRequest("UNKNOWN_ORDER_ITEM", "One or more items are not part of this business.");
        }
        for (ItemRequest requested : request.items()) {
            ItemForOrder item = itemsById.get(requested.itemId());
            if (!item.available()) {
                throw conflict("ITEM_UNAVAILABLE", "One or more items are no longer available.");
            }
            if (item.price() == null) {
                throw badRequest("ITEM_PRICE_REQUIRED", "Only items with a listed price can be requested.");
            }
        }

        Instant now = Instant.now(clock);
        OrderRow order = new OrderRow(
                request.id(),
                user.id(),
                business.id(),
                business.name(),
                requestHash,
                "SUBMITTED",
                request.fulfillment(),
                now.plus(expiresAfter),
                now);
        if (!repository.insertOrder(order)) {
            return replay(repository.find(request.id()).orElseThrow(OrderService::notFound), requestHash, user);
        }
        for (ItemRequest requested : request.items()) {
            ItemForOrder item = itemsById.get(requested.itemId());
            repository.insertItem(order.id(), item.id(), item.name(), requested.quantity(), item.price(),
                    item.currency());
        }
        repository.insertHistory(order.id(), null, "SUBMITTED", "CUSTOMER", user.id(), null, now);
        notifications.orderEvent(order.id(), business.ownerId(), Type.ORDER_SUBMITTED, RecipientRole.MERCHANT, now);
        return view(order, false);
    }

    @Transactional(readOnly = true)
    public List<OrderView> customerOrders(CurrentUser user) {
        return repository.customerOrders(user.id()).stream().map(order -> view(order, false)).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderView> merchantOrders(CurrentUser user) {
        return repository.merchantOrders(user.id()).stream().map(order -> view(order, true)).toList();
    }

    @Transactional(readOnly = true)
    public OrderView customerOrder(UUID id, CurrentUser user) {
        OrderRow order = repository.find(id).filter(found -> user.id().equals(found.customerId()))
                .orElseThrow(OrderService::notFound);
        return view(order, false);
    }

    @Transactional(readOnly = true)
    public OrderView merchantOrder(UUID id, CurrentUser user) {
        OrderRow order = repository.find(id).orElseThrow(OrderService::notFound);
        requireMerchant(order, user);
        return view(order, true);
    }

    @Transactional
    public OrderView act(UUID id, ActionRequest request, CurrentUser user) {
        OrderRow order = repository.lockOrder(id).orElseThrow(OrderService::notFound);
        boolean customer = user.id().equals(order.customerId());
        boolean merchant = isMerchant(order, user);
        if (!customer && !merchant) {
            throw notFound();
        }

        String next = nextStatus(order.status(), request.action(), customer, merchant, request.reason());
        String reason = clean(request.reason());
        Instant now = Instant.now(clock);
        if (repository.transition(order.id(), order.status(), next, now) != 1) {
            throw conflict("ORDER_CHANGED", "This order changed. Refresh and try again.");
        }
        repository.insertHistory(
                order.id(),
                order.status(),
                next,
                customer ? "CUSTOMER" : "MERCHANT",
                user.id(),
                reason,
                now);
        UUID recipientId = customer
                ? repository.businessOwner(order.businessId()).orElse(null)
                : order.customerId();
        RecipientRole recipientRole = customer ? RecipientRole.MERCHANT : RecipientRole.CUSTOMER;
        notifications.orderEvent(order.id(), recipientId, Type.valueOf("ORDER_" + next), recipientRole, now);
        OrderRow updated = repository.find(id).orElseThrow(OrderService::notFound);
        return view(updated, merchant);
    }

    @Scheduled(fixedDelayString = "${app.orders.expiry-scan-interval:PT30S}")
    @Transactional
    public void expireUnansweredOrders() {
        Instant now = Instant.now(clock);
        for (OrderRow order : repository.submittedBefore(now, MAX_EXPIRY_BATCH)) {
            if (repository.transition(order.id(), "SUBMITTED", "EXPIRED", now) == 1) {
                repository.insertHistory(order.id(), "SUBMITTED", "EXPIRED", "SYSTEM", null,
                        "No response before the request expired.", now);
                notifications.orderEvent(
                        order.id(), order.customerId(), Type.ORDER_EXPIRED, RecipientRole.CUSTOMER, now);
            }
        }
    }

    private OrderView replay(OrderRow existing, String requestHash, CurrentUser user) {
        if (!user.id().equals(existing.customerId())) {
            throw conflict("ORDER_ID_TAKEN", "This order request ID is already in use.");
        }
        if (!existing.requestHash().equals(requestHash)) {
            throw conflict("IDEMPOTENCY_CONFLICT", "Use the same order details when retrying a request.");
        }
        return view(existing, false);
    }

    private OrderView view(OrderRow order, boolean merchantView) {
        List<ItemView> items = repository.items(order.id()).stream()
                .map(item -> new ItemView(item.id(), item.name(), item.quantity(), item.unitPrice(), item.currency()))
                .toList();
        List<StatusEvent> history = repository.history(order.id()).stream()
                .map(event -> new StatusEvent(
                        event.fromStatus(), event.toStatus(), event.actorType(), event.reason(), event.createdAt()))
                .toList();
        CustomerContact contact = merchantView
                        && order.customerId() != null
                        && Set.of("SUBMITTED", "ACCEPTED", "READY").contains(order.status())
                ? repository.customerContact(order.customerId()).orElse(null)
                : null;
        return new OrderView(
                order.id(),
                order.businessId(),
                order.businessName(),
                order.status(),
                order.fulfillment(),
                order.expiresAt(),
                order.createdAt(),
                items,
                history,
                contact == null ? null : contact.name(),
                contact == null ? null : contact.phone());
    }

    private boolean isOpen(UUID businessId) {
        LocalDateTime now = LocalDateTime.now(clock.withZone(TimeConfig.BUSINESS_ZONE));
        LocalTime time = now.toLocalTime();
        int today = now.getDayOfWeek().getValue();
        for (LocalTime[] hours : repository.hours(businessId, today)) {
            if (!time.isBefore(hours[0]) && (time.isBefore(hours[1]) || !hours[1].isAfter(hours[0]))) {
                return true;
            }
        }
        int yesterday = today == 1 ? 7 : today - 1;
        for (LocalTime[] hours : repository.hours(businessId, yesterday)) {
            if (!hours[1].isAfter(hours[0]) && time.isBefore(hours[1])) {
                return true;
            }
        }
        return false;
    }

    private String nextStatus(String status, Action action, boolean customer, boolean merchant, String reason) {
        if (customer && "SUBMITTED".equals(status) && action == Action.CANCEL) {
            return "CANCELLED";
        }
        if (merchant && "SUBMITTED".equals(status)) {
            if (action == Action.ACCEPT) return "ACCEPTED";
            if (action == Action.REJECT) return "REJECTED";
        }
        if ("ACCEPTED".equals(status)) {
            if (action == Action.CANCEL && (customer || merchant)) {
                if (clean(reason) == null) {
                    throw badRequest("CANCELLATION_REASON_REQUIRED", "Give a reason when cancelling an accepted order.");
                }
                return "CANCELLED";
            }
            if (merchant && action == Action.READY) return "READY";
        }
        if (merchant && "READY".equals(status)) {
            if (action == Action.COMPLETE) return "COMPLETED";
            if (action == Action.CANCEL) return "CANCELLED";
        }
        throw conflict("INVALID_ORDER_TRANSITION", "This action is not available for the current order status.");
    }

    private boolean isMerchant(OrderRow order, CurrentUser user) {
        return order.businessId() != null && repository.isBusinessOwner(order.businessId(), user.id());
    }

    private void requireMerchant(OrderRow order, CurrentUser user) {
        if (!isMerchant(order, user)) {
            throw notFound();
        }
    }

    private static String requestHash(CreateRequest request) {
        String material = request.businessId() + "|" + request.fulfillment().name() + "|"
                + request.items().stream()
                        .sorted(java.util.Comparator.comparing(item -> item.itemId().toString()))
                        .map(item -> item.itemId() + ":" + item.quantity())
                        .collect(java.util.stream.Collectors.joining("|"));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(material.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is unavailable", error);
        }
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Order or business not found.");
    }

    private static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
