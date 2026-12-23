package com.campx.model.dto;

import com.campx.model.request.ExchangeRequest;

import java.util.List;

/**
 * Request JSON view matching Node.js response contract:
 * uses {@code _id} for request/listing and {@code id} for owner/requester.
 */
public record RequestView(
        String _id,
        String type,
        String status,
        String startDate,
        String endDate,
        int fee,
        int deposit,
        String message,
        boolean ownerHandover,
        boolean requesterHandover,
        boolean ownerReturn,
        boolean requesterReturn,
        boolean isOverdue,
        ParticipantRef owner,
        ParticipantRef requester,
        ListingRef listing
) {
    public record ParticipantRef(String id, String name) {}
    public record ListingRef(String _id, String title, List<String> images) {}

    public static RequestView from(ExchangeRequest r) {
        return new RequestView(
                r.getId(),
                r.getType().getDbValue(),
                r.getStatus().getDbValue(),
                r.getStartDate(),
                r.getEndDate(),
                r.getFee(),
                r.getDeposit(),
                r.getMessage(),
                r.isOwnerHandover(),
                r.isRequesterHandover(),
                r.isOwnerReturn(),
                r.isRequesterReturn(),
                r.isOverdue(),
                new ParticipantRef(r.getOwnerId(), r.getOwnerName()),
                new ParticipantRef(r.getRequesterId(), r.getRequesterName()),
                new ListingRef(r.getListingId(), r.getListingTitle(), r.getListingImages())
        );
    }
}
