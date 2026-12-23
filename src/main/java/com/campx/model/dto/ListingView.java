package com.campx.model.dto;

import com.campx.model.listing.Listing;

import java.util.List;

/**
 * Listing JSON view matching Node.js response contract (uses {@code _id} for listing and owner).
 */
public record ListingView(
        String _id,
        String title,
        String description,
        String category,
        String type,
        int price,
        int deposit,
        String condition,
        String pickupLocation,
        List<String> images,
        int maxRentalDays,
        String createdAt,
        OwnerRef owner
) {
    public record OwnerRef(String _id, String name) {}

    public static ListingView from(Listing listing) {
        return new ListingView(
                listing.getId(),
                listing.getTitle(),
                listing.getDescription(),
                listing.getCategory().getDbValue(),
                listing.getType().getDbValue(),
                listing.getPrice(),
                listing.getDeposit(),
                listing.getCondition().getDbValue(),
                listing.getPickupLocation(),
                listing.getImages(),
                listing.getMaxRentalDays(),
                listing.getCreatedAt(),
                new OwnerRef(listing.getOwnerId(), listing.getOwnerName())
        );
    }
}
