package za.co.kasiconnect.enquiries;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import za.co.kasiconnect.common.error.ApiException;
import za.co.kasiconnect.common.security.CurrentUser;
import za.co.kasiconnect.enquiries.EnquiriesRepository.BusinessForEnquiry;
import za.co.kasiconnect.enquiries.EnquiriesRepository.CustomerContact;
import za.co.kasiconnect.enquiries.EnquiriesRepository.EnquiryRow;
import za.co.kasiconnect.enquiries.EnquiryDtos.CreateRequest;
import za.co.kasiconnect.enquiries.EnquiryDtos.EnquiryView;
import za.co.kasiconnect.notifications.NotificationDtos.RecipientRole;
import za.co.kasiconnect.notifications.NotificationDtos.Type;
import za.co.kasiconnect.notifications.NotificationService;

@Service
public class EnquiriesService {

    private final EnquiriesRepository repository;
    private final NotificationService notifications;
    private final Clock clock;

    EnquiriesService(EnquiriesRepository repository, NotificationService notifications, Clock clock) {
        this.repository = repository;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional
    public EnquiryView create(CreateRequest request, CurrentUser user) {
        BusinessForEnquiry business = repository.lockPublishedBusiness(request.businessId())
                .orElseThrow(EnquiriesService::notFound);
        if (user.id().equals(business.ownerId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OWN_BUSINESS_ENQUIRY",
                    "You cannot send an enquiry to your own business.");
        }
        Instant now = Instant.now(clock);
        UUID id = UUID.randomUUID();
        repository.insert(id, user.id(), business.id(), business.name(), request.message(), now);
        notifications.enquirySubmitted(id, business.ownerId(), RecipientRole.MERCHANT, now);
        return view(repository.find(id).orElseThrow(EnquiriesService::notFound), false);
    }

    @Transactional(readOnly = true)
    public List<EnquiryView> customerEnquiries(CurrentUser user) {
        return repository.forCustomer(user.id()).stream().map(row -> view(row, false)).toList();
    }

    @Transactional(readOnly = true)
    public List<EnquiryView> businessEnquiries(CurrentUser user) {
        return repository.forBusinessOwner(user.id()).stream().map(row -> view(row, true)).toList();
    }

    @Transactional(readOnly = true)
    public EnquiryView customerEnquiry(UUID id, CurrentUser user) {
        EnquiryRow enquiry = repository.find(id)
                .filter(row -> user.id().equals(row.customerId()))
                .orElseThrow(EnquiriesService::notFound);
        return view(enquiry, false);
    }

    @Transactional(readOnly = true)
    public EnquiryView businessEnquiry(UUID id, CurrentUser user) {
        EnquiryRow enquiry = repository.find(id).orElseThrow(EnquiriesService::notFound);
        requireBusinessOwner(enquiry, user);
        return view(enquiry, true);
    }

    @Transactional
    public EnquiryView markHandled(UUID id, CurrentUser user) {
        EnquiryRow enquiry = repository.lock(id).orElseThrow(EnquiriesService::notFound);
        requireBusinessOwner(enquiry, user);
        if ("OPEN".equals(enquiry.status())) {
            repository.markHandled(id, Instant.now(clock));
            enquiry = repository.find(id).orElseThrow(EnquiriesService::notFound);
        }
        return view(enquiry, true);
    }

    private EnquiryView view(EnquiryRow enquiry, boolean merchantView) {
        CustomerContact contact = merchantView && enquiry.customerId() != null
                ? repository.customerContact(enquiry.customerId()).orElse(null)
                : null;
        return new EnquiryView(
                enquiry.id(),
                enquiry.businessId(),
                enquiry.businessName(),
                enquiry.message(),
                enquiry.status(),
                enquiry.createdAt(),
                enquiry.handledAt(),
                contact == null ? null : contact.name(),
                contact == null ? null : contact.phone());
    }

    private void requireBusinessOwner(EnquiryRow enquiry, CurrentUser user) {
        if (enquiry.businessId() == null || !repository.isBusinessOwner(enquiry.businessId(), user.id())) {
            throw notFound();
        }
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Enquiry or business not found.");
    }
}
