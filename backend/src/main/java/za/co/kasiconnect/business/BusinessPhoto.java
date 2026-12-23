package za.co.kasiconnect.business;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "business_photos")
public class BusinessPhoto {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id")
    private Business business;

    private String storageKey;

    private String thumbKey;

    /** Added to a published listing and not yet reviewed. */
    private boolean pending;

    private Instant createdAt;

    protected BusinessPhoto() {
    }

    BusinessPhoto(UUID id, Business business, String storageKey, String thumbKey, boolean pending) {
        this.id = id;
        this.business = business;
        this.storageKey = storageKey;
        this.thumbKey = thumbKey;
        this.pending = pending;
        this.createdAt = Instant.now();
    }

    void publish() {
        this.pending = false;
    }

    public UUID getId() {
        return id;
    }

    public Business getBusiness() {
        return business;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getThumbKey() {
        return thumbKey;
    }

    public boolean isPending() {
        return pending;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
