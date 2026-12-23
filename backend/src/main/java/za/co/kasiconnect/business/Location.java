package za.co.kasiconnect.business;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** The exact point is private; only the public point is ever shown to customers. */
@Embeddable
public class Location {

    private static final String TABLE = "business_locations";

    /** About 500 metres. */
    private static final double GRID_DEGREES = 0.005;

    @Column(table = TABLE)
    private Double latitude;

    @Column(table = TABLE)
    private Double longitude;

    @Column(table = TABLE, name = "public_latitude")
    private Double publicLatitude;

    @Column(table = TABLE, name = "public_longitude")
    private Double publicLongitude;

    @Column(table = TABLE)
    private String suburb;

    @Column(table = TABLE)
    private String landmark;

    @Column(table = TABLE, name = "street_address")
    private String streetAddress;

    protected Location() {
    }

    static Location of(Double latitude, Double longitude, String suburb, String landmark, String streetAddress,
            boolean homeBased, Areas areas) {
        Location location = new Location();
        location.latitude = latitude;
        location.longitude = longitude;
        location.suburb = suburb;
        location.landmark = landmark;
        location.streetAddress = streetAddress;
        location.derivePublicPoint(homeBased, areas);
        return location;
    }

    void derivePublicPoint(boolean homeBased, Areas areas) {
        if (latitude != null && longitude != null) {
            publicLatitude = homeBased ? snap(latitude) : latitude;
            publicLongitude = homeBased ? snap(longitude) : longitude;
        } else {
            var area = areas.find(suburb);
            publicLatitude = area.map(Areas.Area::latitude).orElse(null);
            publicLongitude = area.map(Areas.Area::longitude).orElse(null);
        }
    }

    /** Snapping is deterministic, so repeated saves cannot be averaged to find the true point. */
    static double snap(double value) {
        return Math.round((Math.floor(value / GRID_DEGREES) + 0.5) * GRID_DEGREES * 1e6) / 1e6;
    }

    boolean hasAreaOrPin() {
        return (suburb != null && !suburb.isBlank()) || (latitude != null && longitude != null);
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public Double getPublicLatitude() {
        return publicLatitude;
    }

    public Double getPublicLongitude() {
        return publicLongitude;
    }

    public String getSuburb() {
        return suburb;
    }

    public String getLandmark() {
        return landmark;
    }

    public String getStreetAddress() {
        return streetAddress;
    }
}
