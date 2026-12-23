package com.campx.model.listing;

import com.campx.model.enums.ItemCondition;
import com.campx.model.enums.ListingCategory;
import com.campx.model.enums.ListingType;

import java.util.List;

/**
 * Listing offered for permanent second-hand sale: flat price, no deposit, no borrowing dates,
 * and automatically deactivated once a sale completes.
 */
public class SaleListing extends Listing {

    public SaleListing(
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
        return ListingType.SALE;
    }

    @Override
    public int calculateFee(long days) {
        return getPrice();
    }

    @Override
    public int calculateDeposit() {
        return 0;
    }

    @Override
    public boolean requiresDateRange() {
        return false;
    }

    @Override
    public boolean requiresStartDate() {
        return false;
    }

    @Override
    public boolean deactivatesOnCompletion() {
        return true;
    }

    @Override
    public boolean isValidPricing(int price, int deposit) {
        return price > 0 && deposit == 0;
    }
}
