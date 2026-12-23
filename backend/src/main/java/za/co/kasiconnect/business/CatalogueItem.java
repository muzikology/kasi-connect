package za.co.kasiconnect.business;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "catalogue_items")
public class CatalogueItem {

    public enum Type {
        PRODUCT, SERVICE
    }

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id")
    private Business business;

    @Enumerated(EnumType.STRING)
    private Type type;

    private String name;

    private String description;

    private BigDecimal price;

    private String currency = "ZAR";

    private boolean available;

    private Instant createdAt;

    private Instant updatedAt;

    protected CatalogueItem() {
    }

    CatalogueItem(UUID id, Business business) {
        this.id = id;
        this.business = business;
        this.createdAt = Instant.now();
    }

    void update(Type type, String name, String description, BigDecimal price, boolean available) {
        this.type = type;
        this.name = name;
        this.description = description;
        this.price = price;
        this.available = available;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Type getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public String getCurrency() {
        return currency;
    }

    public boolean isAvailable() {
        return available;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
