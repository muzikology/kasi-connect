package za.co.kasiconnect.business;

import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.SecondaryTable;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "businesses")
@SecondaryTable(name = "business_locations", pkJoinColumns = @PrimaryKeyJoinColumn(name = "business_id"))
public class Business {

    @Embeddable
    public record OpeningHours(@Column(name = "day_of_week") int day, LocalTime opens, LocalTime closes) {
    }

    @Embeddable
    public record CategoryLink(UUID categoryId, boolean pending) {
    }

    @Id
    private UUID id;

    private UUID ownerId;
    private String ownerPhone;
    private UUID agentId;
    private String name;
    private String description;
    private String phone;
    private String whatsapp;

    @Enumerated(EnumType.STRING)
    private ListingStatus status = ListingStatus.DRAFT;

    private boolean offersDelivery;
    private boolean offersCollection;
    private boolean homeBased;
    private String statusReason;
    private String pendingName;
    private boolean pendingCategories;
    private boolean identityVerified;
    private Instant submittedAt;
    private Instant publishedAt;
    private Instant detailsConfirmedAt;
    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private Long version;

    @Embedded
    private Location location;

    @ElementCollection
    @CollectionTable(name = "business_categories", joinColumns = @JoinColumn(name = "business_id"))
    private Set<CategoryLink> categories = new LinkedHashSet<>();

    @ElementCollection
    @CollectionTable(name = "business_hours", joinColumns = @JoinColumn(name = "business_id"))
    private Set<OpeningHours> hours = new LinkedHashSet<>();

    @OneToMany(mappedBy = "business", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt")
    private List<CatalogueItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "business", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt")
    private List<BusinessPhoto> photos = new ArrayList<>();

    protected Business() {
    }

    Business(UUID id, UUID ownerId, String ownerPhone, UUID agentId) {
        this.id = id;
        this.ownerId = ownerId;
        this.ownerPhone = ownerPhone;
        this.agentId = agentId;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    void describe(String description, String phone, String whatsapp, boolean offersDelivery, boolean offersCollection,
            boolean homeBased) {
        this.description = description;
        this.phone = phone;
        this.whatsapp = whatsapp;
        this.offersDelivery = offersDelivery;
        this.offersCollection = offersCollection;
        this.homeBased = homeBased;
        touch();
    }

    /** On a live listing a new name waits for review; the old one stays visible. */
    void rename(String newName) {
        if (isLive() && !newName.equals(name)) {
            pendingName = newName;
        } else {
            name = newName;
            pendingName = null;
        }
        touch();
    }

    void categorise(Set<UUID> ids) {
        boolean changedOnLive = isLive() && !ids.equals(categoryIds(false));
        categories.removeIf(link -> !changedOnLive || link.pending());
        ids.forEach(id -> categories.add(new CategoryLink(id, changedOnLive)));
        pendingCategories = changedOnLive;
        touch();
    }

    void locate(Location newLocation) {
        this.location = newLocation;
        touch();
    }

    void setHours(Set<OpeningHours> newHours) {
        hours.clear();
        hours.addAll(newHours);
        touch();
    }

    void claimBy(UUID userId) {
        ownerId = userId;
        touch();
    }

    void touch() {
        updatedAt = Instant.now();
    }

    boolean isLive() {
        return status == ListingStatus.PUBLISHED || status == ListingStatus.SUSPENDED;
    }

    void submit() {
        status = ListingStatus.PENDING_REVIEW;
        statusReason = null;
        submittedAt = Instant.now();
        touch();
    }

    public void approve() {
        status = ListingStatus.PUBLISHED;
        statusReason = null;
        publishedAt = Instant.now();
        detailsConfirmedAt = publishedAt;
        photos.forEach(BusinessPhoto::publish);
        touch();
    }

    public void reject(String reason) {
        status = ListingStatus.REJECTED;
        statusReason = reason;
        touch();
    }

    public void suspend(String reason) {
        status = ListingStatus.SUSPENDED;
        statusReason = reason;
        touch();
    }

    public void reinstate() {
        status = ListingStatus.PUBLISHED;
        statusReason = null;
        touch();
    }

    public boolean hasPendingChanges() {
        return pendingName != null || pendingCategories || photos.stream().anyMatch(BusinessPhoto::isPending);
    }

    public void approveChanges() {
        if (pendingName != null) {
            name = pendingName;
            pendingName = null;
        }
        if (pendingCategories) {
            Set<UUID> next = categoryIds(true);
            categories.clear();
            next.forEach(id -> categories.add(new CategoryLink(id, false)));
            pendingCategories = false;
        }
        photos.forEach(BusinessPhoto::publish);
        statusReason = null;
        touch();
    }

    /** Returns the discarded photos so their files can be removed. */
    public List<BusinessPhoto> rejectChanges(String reason) {
        List<BusinessPhoto> discarded = photos.stream().filter(BusinessPhoto::isPending).toList();
        photos.removeAll(discarded);
        categories.removeIf(CategoryLink::pending);
        pendingName = null;
        pendingCategories = false;
        statusReason = reason;
        touch();
        return discarded;
    }

    public void setIdentityVerified(boolean verified) {
        identityVerified = verified;
        touch();
    }

    void confirmDetails() {
        detailsConfirmedAt = Instant.now();
        touch();
    }

    public Set<UUID> categoryIds(boolean pending) {
        var ids = new LinkedHashSet<UUID>();
        categories.stream().filter(link -> link.pending() == pending).forEach(link -> ids.add(link.categoryId()));
        return ids;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getOwnerPhone() {
        return ownerPhone;
    }

    public UUID getAgentId() {
        return agentId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getPhone() {
        return phone;
    }

    public String getWhatsapp() {
        return whatsapp;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public boolean isOffersDelivery() {
        return offersDelivery;
    }

    public boolean isOffersCollection() {
        return offersCollection;
    }

    public boolean isHomeBased() {
        return homeBased;
    }

    public String getStatusReason() {
        return statusReason;
    }

    public String getPendingName() {
        return pendingName;
    }

    public boolean isPendingCategories() {
        return pendingCategories;
    }

    public boolean isIdentityVerified() {
        return identityVerified;
    }

    /** Verified when the contact number is the one the owner signed in with. */
    public boolean isPhoneVerified() {
        return ownerId != null && ownerPhone.equals(phone);
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public Instant getDetailsConfirmedAt() {
        return detailsConfirmedAt;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Location getLocation() {
        return location;
    }

    public Set<OpeningHours> getHours() {
        return hours;
    }

    public List<CatalogueItem> getItems() {
        return items;
    }

    public List<BusinessPhoto> getPhotos() {
        return photos;
    }
}
