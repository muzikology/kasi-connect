package za.co.kasiconnect.business;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import jakarta.persistence.EntityManager;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.identity.AuthService;
import za.co.kasiconnect.identity.ConsentService;
import za.co.kasiconnect.identity.PhoneNumbers;
import za.co.kasiconnect.identity.Role;
import za.co.kasiconnect.identity.User;
import za.co.kasiconnect.identity.UserRepository;
import za.co.kasiconnect.media.ImageProcessor;
import za.co.kasiconnect.media.StorageCleanup;
import za.co.kasiconnect.media.StorageService;

/** Listing management by owners and assisting agents. */
@Service
@Transactional
public class BusinessService {

    static final int MAX_PHOTOS = 8;
    static final int MAX_ITEMS = 100;
    static final int MAX_LISTINGS = 10;
    static final Duration UNCLAIMED_DRAFT_LIFETIME = Duration.ofDays(30);

    private final BusinessRepository businesses;
    private final CategoryRepository categories;
    private final UserRepository users;
    private final ConsentService consents;
    private final Areas areas;
    private final ImageProcessor images;
    private final StorageService storage;
    private final ApplicationEventPublisher events;
    private final EntityManager entityManager;

    public BusinessService(BusinessRepository businesses, CategoryRepository categories, UserRepository users,
            ConsentService consents, Areas areas, ImageProcessor images, StorageService storage,
            ApplicationEventPublisher events, EntityManager entityManager) {
        this.entityManager = entityManager;
        this.businesses = businesses;
        this.categories = categories;
        this.users = users;
        this.consents = consents;
        this.areas = areas;
        this.images = images;
        this.storage = storage;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<BusinessDtos.ManagedBusiness> list(CurrentUser user) {
        return businesses.managedBy(user.id()).stream()
                .filter(b -> canManage(b, user))
                .map(BusinessMapper::toManaged)
                .toList();
    }

    @Transactional(readOnly = true)
    public BusinessDtos.ManagedBusiness get(UUID id, CurrentUser user) {
        return BusinessMapper.toManaged(managed(id, user));
    }

    public BusinessDtos.ManagedBusiness create(BusinessDtos.BusinessRequest request, CurrentUser user) {
        User owner = users.findById(user.id()).orElseThrow(BusinessService::notFound);
        BusinessDtos.ManagedBusiness created = create(request, owner.getId(), owner.getPhone(), null, user);
        owner.grant(Role.OWNER);
        return created;
    }

    public BusinessDtos.ManagedBusiness createForOwner(BusinessDtos.AgentBusinessRequest request, CurrentUser agent) {
        String phone = PhoneNumbers.normalise(request.ownerPhone());
        User owner = users.findByPhone(phone).orElse(null);
        BusinessDtos.ManagedBusiness created = create(request.business(), owner == null ? null : owner.getId(), phone,
                agent.id(), agent);
        if (owner != null) {
            owner.grant(Role.OWNER);
        }
        return created;
    }

    private BusinessDtos.ManagedBusiness create(BusinessDtos.BusinessRequest request, UUID ownerId,
            String ownerPhone, UUID agentId, CurrentUser user) {
        UUID id = request.id() == null ? UUID.randomUUID() : request.id();
        if (businesses.existsById(id)) {
            return get(id, user);
        }
        if (ownerId != null && businesses.countByOwnerId(ownerId) >= MAX_LISTINGS) {
            throw conflict("LISTING_LIMIT", "You have reached the number of listings allowed.");
        }
        Business business = new Business(id, ownerId, ownerPhone, agentId);
        apply(business, request);
        return BusinessMapper.toManaged(businesses.save(business));
    }

    public BusinessDtos.ManagedBusiness update(UUID id, BusinessDtos.BusinessRequest request, CurrentUser user) {
        return change(id, user, business -> apply(business, request));
    }

    public void delete(UUID id, CurrentUser user) {
        Business business = managed(id, user);
        if (!user.id().equals(business.getOwnerId()) && business.getStatus() != ListingStatus.DRAFT) {
            throw notFound();
        }
        remove(business);
    }

    public void remove(Business business) {
        orphan(business.getPhotos());
        businesses.delete(business);
    }

    public BusinessDtos.ManagedBusiness setHours(UUID id, BusinessDtos.HoursRequest request, CurrentUser user) {
        Set<Business.OpeningHours> hours = new LinkedHashSet<>();
        Set<String> starts = new LinkedHashSet<>();
        for (BusinessDtos.HoursEntry entry : request.hours()) {
            if (!starts.add(entry.day() + " " + entry.opens())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "DUPLICATE_HOURS",
                        "Two periods start at the same time on one day.");
            }
            hours.add(new Business.OpeningHours(entry.day(), entry.opens(), entry.closes()));
        }
        return change(id, user, business -> business.setHours(hours));
    }

    /** Adds the item, or replaces the one with the same id, so retries are harmless. */
    public BusinessDtos.ManagedBusiness saveItem(UUID id, UUID itemId, BusinessDtos.ItemRequest request,
            CurrentUser user) {
        return change(id, user, business -> {
            UUID wanted = itemId != null ? itemId : request.id() != null ? request.id() : UUID.randomUUID();
            CatalogueItem item = business.getItems().stream()
                    .filter(existing -> existing.getId().equals(wanted))
                    .findFirst()
                    .orElse(null);
            if (item == null) {
                if (itemId != null) {
                    throw notFound();
                }
                if (business.getItems().size() >= MAX_ITEMS) {
                    throw conflict("ITEM_LIMIT", "You have reached the number of items allowed.");
                }
                // Item ids are public, so one that belongs to another listing must never be adopted.
                if (entityManager.find(CatalogueItem.class, wanted) != null) {
                    throw conflict("ITEM_ID_TAKEN", "Use a new id for this item.");
                }
                item = new CatalogueItem(wanted, business);
                business.getItems().add(item);
            }
            item.update(request.type(), request.name().strip(), clean(request.description()), request.price(),
                    request.available());
            business.touch();
        });
    }

    public BusinessDtos.ManagedBusiness removeItem(UUID id, UUID itemId, CurrentUser user) {
        return change(id, user, business -> {
            business.getItems().removeIf(item -> item.getId().equals(itemId));
            business.touch();
        });
    }

    public BusinessDtos.ManagedBusiness addPhoto(UUID id, byte[] upload, CurrentUser user) {
        return change(id, user, business -> {
            if (business.getPhotos().size() >= MAX_PHOTOS) {
                throw conflict("PHOTO_LIMIT", "Remove a photo before adding another.");
            }
            ImageProcessor.Processed processed = images.process(upload);
            UUID photoId = UUID.randomUUID();
            String key = "businesses/" + business.getId() + "/" + photoId;
            storage.put(key + ".jpg", processed.image());
            storage.put(key + "-thumb.jpg", processed.thumbnail());
            business.getPhotos().add(new BusinessPhoto(photoId, business, key + ".jpg", key + "-thumb.jpg",
                    business.isLive()));
            business.touch();
        });
    }

    public BusinessDtos.ManagedBusiness removePhoto(UUID id, UUID photoId, CurrentUser user) {
        return change(id, user, business -> {
            List<BusinessPhoto> removed = business.getPhotos().stream()
                    .filter(photo -> photo.getId().equals(photoId))
                    .toList();
            business.getPhotos().removeAll(removed);
            orphan(removed);
            business.touch();
        });
    }

    public BusinessDtos.ManagedBusiness submit(UUID id, CurrentUser user) {
        Business business = managed(id, user);
        if (!user.id().equals(business.getOwnerId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "OWNER_MUST_SUBMIT",
                    "The owner must sign in and submit this listing.");
        }
        if (business.getStatus() == ListingStatus.PENDING_REVIEW) {
            return BusinessMapper.toManaged(business);
        }
        if (business.getStatus() != ListingStatus.DRAFT && business.getStatus() != ListingStatus.REJECTED) {
            throw conflict("INVALID_STATE", "This listing cannot be submitted.");
        }
        if (!consents.acceptedCurrent(user.id())) {
            throw conflict("CONSENT_REQUIRED", "Please accept the current terms and privacy notice.");
        }
        List<String> missing = BusinessMapper.missingToSubmit(business);
        if (!missing.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "LISTING_INCOMPLETE",
                    "Still needed: " + String.join(", ", missing) + ".");
        }
        business.submit();
        return BusinessMapper.toManaged(business);
    }

    public BusinessDtos.ManagedBusiness confirm(UUID id, CurrentUser user) {
        return change(id, user, Business::confirmDetails);
    }

    /** Hands drafts made by an agent to the owner once their number is verified. */
    @EventListener
    void claimDrafts(AuthService.PhoneVerified event) {
        List<Business> waiting = businesses.findByOwnerIdIsNullAndOwnerPhone(event.phone());
        if (!waiting.isEmpty()) {
            waiting.forEach(business -> business.claimBy(event.userId()));
            users.findById(event.userId()).ifPresent(user -> user.grant(Role.OWNER));
        }
    }

    @Scheduled(fixedDelayString = "PT12H", initialDelayString = "PT5M")
    public void purgeUnclaimedDrafts() {
        businesses.findByOwnerIdIsNullAndStatusAndCreatedAtBefore(ListingStatus.DRAFT,
                        Instant.now().minus(UNCLAIMED_DRAFT_LIFETIME))
                .forEach(this::remove);
    }

    private BusinessDtos.ManagedBusiness change(UUID id, CurrentUser user, Consumer<Business> edit) {
        Business business = managed(id, user);
        edit.accept(business);
        return BusinessMapper.toManaged(businesses.saveAndFlush(business));
    }

    private Business managed(UUID id, CurrentUser user) {
        // Other people's listings are reported as missing, not forbidden.
        return businesses.findById(id).filter(b -> canManage(b, user)).orElseThrow(BusinessService::notFound);
    }

    private static boolean canManage(Business business, CurrentUser user) {
        return user.id().equals(business.getOwnerId())
                || (user.id().equals(business.getAgentId()) && user.roles().contains("AGENT")
                        && business.getStatus() == ListingStatus.DRAFT);
    }

    private void apply(Business business, BusinessDtos.BusinessRequest request) {
        if (!categories.allExist(request.categoryIds())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNKNOWN_CATEGORY", "Choose a listed category.");
        }
        business.describe(clean(request.description()), phone(request.phone()), phone(request.whatsapp()),
                request.offersDelivery(), request.offersCollection(), request.homeBased());
        business.rename(request.name().strip());
        business.categorise(request.categoryIds());
        BusinessDtos.LocationRequest l = request.location();
        if (l != null) {
            business.locate(Location.of(l.latitude(), l.longitude(), clean(l.suburb()), clean(l.landmark()),
                    clean(l.streetAddress()), request.homeBased(), areas));
        } else if (business.getLocation() != null) {
            business.getLocation().derivePublicPoint(request.homeBased(), areas);
        }
    }

    private void orphan(List<BusinessPhoto> photos) {
        if (!photos.isEmpty()) {
            events.publishEvent(new StorageCleanup.FilesOrphaned(photos.stream()
                    .flatMap(p -> List.of(p.getStorageKey(), p.getThumbKey()).stream())
                    .toList()));
        }
    }

    private static String phone(String raw) {
        return clean(raw) == null ? null : PhoneNumbers.normalise(raw);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Listing not found.");
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
