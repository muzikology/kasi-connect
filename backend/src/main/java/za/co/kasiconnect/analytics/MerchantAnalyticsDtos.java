package za.co.kasiconnect.analytics;

import java.math.BigDecimal;
import java.time.Instant;

public final class MerchantAnalyticsDtos {

    private MerchantAnalyticsDtos() {
    }

    public record OrderCounts(
            long submitted,
            long accepted,
            long rejected,
            long cancelled,
            long expired,
            long ready,
            long completed) {
    }

    public record MerchantAnalytics(
            int periodDays,
            Instant fromInclusive,
            Instant toExclusive,
            long enquiryTotal,
            long enquiryOpen,
            long enquiryHandled,
            OrderCounts orders,
            long totalSavedFavourites,
            BigDecimal allTimeApprovedReviewAverage,
            long allTimeApprovedReviewCount) {
    }
}
