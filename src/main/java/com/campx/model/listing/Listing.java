package com.campx.model.listing;

import com.campx.model.base.BaseEntity;
import com.campx.model.enums.ItemCondition;
import com.campx.model.enums.ListingCategory;
import com.campx.model.enums.ListingType;

import java.util.Collections;
import java.util.List;

/**
 * Abstract superclass representing a marketplace listing in CampX.
 * Subclasses encapsulate pricing, deposit, date requirements, and completion side effects
 * for free borrows, daily rentals, and second-hand sales.
 */
public abstract class Listing extends BaseEntity {

    public static final int DEFAULT_MAX_RENTAL_DAYS = 30;

    private final String ownerId;
    private final String ownerName;
    private final String title;
    private final String description;
    private final ListingCategory category;
    private final int price;
    private final int deposit;
    private final ItemCondition condition;
    private final String pickupLocation;
    private final List<String> images;
    private final int maxRentalDays;
    private final boolean active;
    private final String hiddenAt;
    private final String hiddenReason;

    protected Listing(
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
        super(id, createdAt);
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.title = title;
        this.description = description == null ? "" : description;
        this.category = category;
        this.price = price;
        this.deposit = deposit;
        this.condition = condition;
        this.pickupLocation = pickupLocation == null ? "" : pickupLocation;
        this.images = images == null ? List.of() : Collections.unmodifiableList(List.copyOf(images));
        this.maxRentalDays = maxRentalDays > 0 ? maxRentalDays : DEFAULT_MAX_RENTAL_DAYS;
        this.active = active;
        this.hiddenAt = hiddenAt;
        this.hiddenReason = hiddenReason;
    }

    public abstract ListingType getType();

    public abstract int calculateFee(long days);

    public abstract int calculateDeposit();

    public abstract boolean requiresDateRange();

    public abstract boolean requiresStartDate();

    public abstract boolean deactivatesOnCompletion();

    public abstract boolean isValidPricing(int price, int deposit);

    public String getOwnerId() {
        return ownerId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public ListingCategory getCategory() {
        return category;
    }

    public int getPrice() {
        return price;
    }

    public int getDeposit() {
        return deposit;
    }

    public ItemCondition getCondition() {
        return condition;
    }

    public String getPickupLocation() {
        return pickupLocation;
    }

    public List<String> getImages() {
        return images;
    }

    public int getMaxRentalDays() {
        return maxRentalDays;
    }

    public boolean isActive() {
        return active;
    }

    public String getHiddenAt() {
        return hiddenAt;
    }

    public String getHiddenReason() {
        return hiddenReason;
    }
}
