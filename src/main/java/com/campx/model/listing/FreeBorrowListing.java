package com.campx.model.listing;

import com.campx.model.enums.ItemCondition;
import com.campx.model.enums.ListingCategory;
import com.campx.model.enums.ListingType;

import java.util.List;

/**
 * Listing offered free to borrow: zero fee, zero deposit, pickup defaults to today, return date required.
 */
public class FreeBorrowListing extends Listing {

    public FreeBorrowListing(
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
        return ListingType.FREE;
    }

    @Override
    public int calculateFee(long days) {
        return 0;
    }

    @Override
    public int calculateDeposit() {
        return 0;
    }

    @Override
    public boolean requiresDateRange() {
        return true;
    }

    @Override
    public boolean requiresStartDate() {
        return false;
    }

    @Override
    public boolean deactivatesOnCompletion() {
        return false;
    }

    @Override
    public boolean isValidPricing(int price, int deposit) {
        return price == 0 && deposit == 0;
    }
}
