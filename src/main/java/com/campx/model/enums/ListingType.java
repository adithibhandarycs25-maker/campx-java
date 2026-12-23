package com.campx.model.enums;

import java.util.Optional;

public enum ListingType {
    FREE("free"),
    RENT("rent"),
    SALE("sale");

    private final String dbValue;

    ListingType(String dbValue) {
        this.dbValue = dbValue;
    }

    public String getDbValue() {
        return dbValue;
    }

    public static Optional<ListingType> fromDbValue(String value) {
        if (value == null) return Optional.empty();
        for (ListingType type : values()) {
            if (type.dbValue.equals(value)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
