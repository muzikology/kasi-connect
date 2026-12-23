package za.co.kasiconnect.business;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class BusinessMapper {

    static final Duration CONFIRM_EVERY = Duration.ofDays(30);

    private BusinessMapper() {
    }

    public static BusinessDtos.ManagedBusiness toManaged(Business b) {
        Location l = b.getLocation();
        return new BusinessDtos.ManagedBusiness(
                b.getId(), b.getName(), b.getDescription(), b.getPhone(), b.getWhatsapp(), b.getOwnerPhone(),
                b.getStatus(), b.getStatusReason(), b.isOffersDelivery(), b.isOffersCollection(), b.isHomeBased(),
                b.categoryIds(false), b.getPendingName(), b.categoryIds(true), b.hasPendingChanges(),
                l == null ? null : new BusinessDtos.LocationView(l.getLatitude(), l.getLongitude(), l.getSuburb(),
                        l.getLandmark(), l.getStreetAddress()),
                b.getHours().stream()
                        .sorted(Comparator.comparingInt(Business.OpeningHours::day)
                                .thenComparing(Business.OpeningHours::opens))
                        .map(h -> new BusinessDtos.HoursEntry(h.day(), h.opens(), h.closes()))
                        .toList(),
                b.getItems().stream().map(BusinessMapper::toItem).toList(),
                b.getPhotos().stream().map(p -> new BusinessDtos.PhotoView(p.getId(), p.isPending())).toList(),
                b.isPhoneVerified(), b.isIdentityVerified(), b.getAgentId() != null,
                b.getStatus() == ListingStatus.PUBLISHED && b.getDetailsConfirmedAt() != null
                        && b.getDetailsConfirmedAt().isBefore(Instant.now().minus(CONFIRM_EVERY)),
                missingToSubmit(b), b.getUpdatedAt(), b.getVersion());
    }

    public static BusinessDtos.ItemView toItem(CatalogueItem i) {
        return new BusinessDtos.ItemView(i.getId(), i.getType(), i.getName(), i.getDescription(), i.getPrice(),
                i.getCurrency(), i.isAvailable());
    }

    static List<String> missingToSubmit(Business b) {
        var missing = new ArrayList<String>();
        if (b.getName() == null || b.getName().isBlank()) {
            missing.add("name");
        }
        if (b.categoryIds(false).isEmpty() && b.categoryIds(true).isEmpty()) {
            missing.add("category");
        }
        if (b.getPhone() == null) {
            missing.add("phone");
        }
        if (b.getLocation() == null || !b.getLocation().hasAreaOrPin()) {
            missing.add("location");
        }
        if (b.getItems().isEmpty()) {
            missing.add("item");
        }
        return missing;
    }
}
