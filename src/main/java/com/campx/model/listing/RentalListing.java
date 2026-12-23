package com.campx.model.listing;

import com.campx.model.enums.ItemCondition;
import com.campx.model.enums.ListingCategory;
import com.campx.model.enums.ListingType;

import java.util.List;

/**
 * Listing offered for daily rental: fee scales with duration and refundable deposit applies.
 */
public class RentalListing extends Listing {

    public RentalListing(
            String id, String ownerId, String ownerName, String title, String description,
            ListingCategory category, int price, int deposit, ItemCondition condition,
            String pickupLocation, List<String> images, int maxRentalDays,
            boolean active, String hiddenAt, String hiddenReason, String createdAt
    ) {
        super(id, ownerId, ownerName, title, description, category, price, deposit, condition,
                pickupLocation, images, maxRentalDays, active, hiddenAt, hiddenReason, createdAt);
    }

    @Override
    public ListingType getType() {
        return ListingType.RENT;
    }

    @Override
    public int calculateFee(long days) {
        return Math.toIntExact(Math.multiplyExact(days, (long) getPrice()));
    }

    @Override
    public int calculateDeposit() {
        return getDeposit();
    }

    @Override
    public boolean requiresDateRange() {
        return true;
    }

    @Override
    public boolean requiresStartDate() {
        return true;
    }

    @Override
    public boolean deactivatesOnCompletion() {
        return false;
    }

    @Override
    public boolean isValidPricing(int price, int deposit) {
        return price > 0 && deposit >= 0;
    }
}
