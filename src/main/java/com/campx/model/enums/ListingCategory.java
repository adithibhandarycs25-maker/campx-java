package com.campx.model.enums;

import java.util.Optional;

public enum ListingCategory {
    BOOKS("Books"),
    ELECTRONICS("Electronics"),
    LAB_GEAR("Lab & gear"),
    CLOTHING("Clothing"),
    SPORTS("Sports"),
    EVENTS("Events"),
    OTHER("Other");

    private final String dbValue;

    ListingCategory(String dbValue) {
        this.dbValue = dbValue;
    }

    public String getDbValue() {
        return dbValue;
    }

    public static Optional<ListingCategory> fromDbValue(String value) {
        if (value == null) return Optional.empty();
        for (ListingCategory category : values()) {
            if (category.dbValue.equals(value)) {
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }
}
