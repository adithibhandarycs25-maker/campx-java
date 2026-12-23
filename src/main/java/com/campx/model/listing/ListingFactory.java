package com.campx.model.listing;

import com.campx.model.enums.ItemCondition;
import com.campx.model.enums.ListingCategory;
import com.campx.model.enums.ListingType;

import java.util.List;

/**
 * Factory instantiating the concrete {@link Listing} subclass matching a {@link ListingType}.
 */
public final class ListingFactory {

    private ListingFactory() {
    }

    public static Listing create(
            ListingType type,
            String id,
            String ownerId,
            String ownerName,
            String title,
            String description,
            ListingCategory category,
            int price,
            int deposit,
            ItemCondition condition,
            String pickupLocation,
            List<String> images,
            int maxRentalDays,
            boolean active,
            String hiddenAt,
            String hiddenReason,
            String createdAt
    ) {
        return switch (type) {
            case FREE -> new FreeBorrowListing(id, ownerId, ownerName, title, description, category,
                    price, deposit, condition, pickupLocation, images, maxRentalDays, active,
                    hiddenAt, hiddenReason, createdAt);
            case RENT -> new RentalListing(id, ownerId, ownerName, title, description, category,
                    price, deposit, condition, pickupLocation, images, maxRentalDays, active,
                    hiddenAt, hiddenReason, createdAt);
            case SALE -> new SaleListing(id, ownerId, ownerName, title, description, category,
                    price, deposit, condition, pickupLocation, images, maxRentalDays, active,
                    hiddenAt, hiddenReason, createdAt);
        };
    }

    public static boolean isValidPricingFor(ListingType type, int price, int deposit) {
        return create(type, "validation", "", "", "", "", ListingCategory.OTHER,
                price, deposit, ItemCondition.GOOD, "", List.of(), Listing.DEFAULT_MAX_RENTAL_DAYS,
                true, null, null, null).isValidPricing(price, deposit);
    }
}
