package za.co.kasiconnect.business;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BusinessRepository extends JpaRepository<Business, UUID> {

    @Query("select b from Business b where b.ownerId = ?1 or b.agentId = ?1 order by b.createdAt desc")
    List<Business> managedBy(UUID userId);

    List<Business> findByOwnerIdOrOwnerPhone(UUID ownerId, String ownerPhone);

    List<Business> findByOwnerIdIsNullAndOwnerPhone(String ownerPhone);

    List<Business> findByOwnerIdIsNullAndStatusAndCreatedAtBefore(ListingStatus status, Instant before);

    long countByOwnerId(UUID ownerId);

    Page<Business> findByStatus(ListingStatus status, Pageable pageable);

    /** The review queue: new submissions and live listings with unreviewed changes. */
    @Query("""
            select b from Business b
            where b.status = za.co.kasiconnect.business.ListingStatus.PENDING_REVIEW
               or (b.status = za.co.kasiconnect.business.ListingStatus.PUBLISHED
                   and (b.pendingName is not null or b.pendingCategories = true
                        or exists (select p.id from BusinessPhoto p where p.business = b and p.pending = true)))
            """)
    Page<Business> reviewQueue(Pageable pageable);
}
