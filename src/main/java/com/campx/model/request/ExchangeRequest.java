package com.campx.model.request;

import com.campx.model.base.BaseEntity;
import com.campx.model.enums.ListingType;
import com.campx.model.enums.RequestStatus;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;

/**
 * Represents a borrowing, rental, or purchase exchange request between two students.
 */
public class ExchangeRequest extends BaseEntity {

    private final String listingId;
    private final String ownerId;
    private final String requesterId;
    private final ListingType type;
    private final RequestStatus status;
    private final String startDate;
    private final String endDate;
    private final int fee;
    private final int deposit;
    private final String message;
    private final String idempotencyKey;
    private final boolean ownerHandover;
    private final boolean requesterHandover;
    private final boolean ownerReturn;
    private final boolean requesterReturn;
    private final String damageNotes;
    private final String disputeReason;
    private final String adminNote;
    private final String resolvedAt;
    private final String resolvedBy;

    // Optional joined display fields
    private final String listingTitle;
    private final List<String> listingImages;
    private final Boolean listingActive;
    private final String ownerName;
    private final String ownerEmail;
    private final String requesterName;
    private final String requesterEmail;

    public ExchangeRequest(
            String id,
            String listingId,
            String ownerId,
            String requesterId,
            ListingType type,
            RequestStatus status,
            String startDate,
            String endDate,
            int fee,
            int deposit,
            String message,
            String idempotencyKey,
            boolean ownerHandover,
            boolean requesterHandover,
            boolean ownerReturn,
            boolean requesterReturn,
            String damageNotes,
            String disputeReason,
            String adminNote,
            String resolvedAt,
            String resolvedBy,
            String createdAt,
            String listingTitle,
            List<String> listingImages,
            Boolean listingActive,
            String ownerName,
            String ownerEmail,
            String requesterName,
            String requesterEmail
    ) {
        super(id, createdAt);
        this.listingId = listingId;
        this.ownerId = ownerId;
        this.requesterId = requesterId;
        this.type = type;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
        this.fee = fee;
        this.deposit = deposit;
        this.message = message == null ? "" : message;
        this.idempotencyKey = idempotencyKey;
        this.ownerHandover = ownerHandover;
        this.requesterHandover = requesterHandover;
        this.ownerReturn = ownerReturn;
        this.requesterReturn = requesterReturn;
        this.damageNotes = damageNotes;
        this.disputeReason = disputeReason;
        this.adminNote = adminNote;
        this.resolvedAt = resolvedAt;
        this.resolvedBy = resolvedBy;
        this.listingTitle = listingTitle;
        this.listingImages = listingImages == null ? List.of() : Collections.unmodifiableList(List.copyOf(listingImages));
        this.listingActive = listingActive;
        this.ownerName = ownerName;
        this.ownerEmail = ownerEmail;
        this.requesterName = requesterName;
        this.requesterEmail = requesterEmail;
    }

    public boolean isParticipant(String userId) {
        return ownerId.equals(userId) || requesterId.equals(userId);
    }

    public boolean isOwner(String userId) {
        return ownerId.equals(userId);
    }

    public boolean isOverdue() {
        if (endDate == null || endDate.isBlank() || status != RequestStatus.HANDED_OVER) {
            return false;
        }
        String todayUtc = LocalDate.now(ZoneOffset.UTC).toString();
        return endDate.compareTo(todayUtc) < 0;
    }

    public String getListingId() { return listingId; }
    public String getOwnerId() { return ownerId; }
    public String getRequesterId() { return requesterId; }
    public ListingType getType() { return type; }
    public RequestStatus getStatus() { return status; }
    public String getStartDate() { return startDate; }
    public String getEndDate() { return endDate; }
    public int getFee() { return fee; }
    public int getDeposit() { return deposit; }
    public String getMessage() { return message; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public boolean isOwnerHandover() { return ownerHandover; }
    public boolean isRequesterHandover() { return requesterHandover; }
    public boolean isOwnerReturn() { return ownerReturn; }
    public boolean isRequesterReturn() { return requesterReturn; }
    public String getDamageNotes() { return damageNotes; }
    public String getDisputeReason() { return disputeReason; }
    public String getAdminNote() { return adminNote; }
    public String getResolvedAt() { return resolvedAt; }
    public String getResolvedBy() { return resolvedBy; }
    public String getListingTitle() { return listingTitle; }
    public List<String> getListingImages() { return listingImages; }
    public Boolean getListingActive() { return listingActive; }
    public String getOwnerName() { return ownerName; }
    public String getOwnerEmail() { return ownerEmail; }
    public String getRequesterName() { return requesterName; }
    public String getRequesterEmail() { return requesterEmail; }
}
