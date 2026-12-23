package com.campx.model.dto;

import com.campx.model.request.ExchangeRequest;

import java.util.List;

/**
 * Admin moderation report view matching Node.js response contract (uses {@code _id} on all refs).
 */
public record ReportView(
        String _id,
        String kind,
        String createdAt,
        String type,
        String startDate,
        String endDate,
        int fee,
        int deposit,
        String message,
        String disputeReason,
        String damageNotes,
        ListingSummary listing,
        AccountSummary owner,
        AccountSummary requester
) {
    public record ListingSummary(String _id, String title, List<String> images, boolean active) {}
    public record AccountSummary(String _id, String name, String email) {}

    public static ReportView from(ExchangeRequest r) {
        boolean isDamage = r.getDamageNotes() != null && !r.getDamageNotes().isEmpty();
        return new ReportView(
                r.getId(),
                isDamage ? "damage" : "dispute",
                r.getCreatedAt(),
                r.getType().getDbValue(),
                r.getStartDate(),
                r.getEndDate(),
                r.getFee(),
                r.getDeposit(),
                r.getMessage(),
                r.getDisputeReason(),
                r.getDamageNotes(),
                new ListingSummary(
                        r.getListingId(),
                        r.getListingTitle(),
                        r.getListingImages(),
                        Boolean.TRUE.equals(r.getListingActive())
                ),
                new AccountSummary(r.getOwnerId(), r.getOwnerName(), r.getOwnerEmail()),
                new AccountSummary(r.getRequesterId(), r.getRequesterName(), r.getRequesterEmail())
        );
    }
}
