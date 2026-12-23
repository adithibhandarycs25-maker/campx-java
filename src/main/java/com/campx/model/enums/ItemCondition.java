package com.campx.model.enums;

import java.util.Optional;

public enum ItemCondition {
    NEW("new"),
    LIKE_NEW("like_new"),
    GOOD("good"),
    FAIR("fair");

    private final String dbValue;

    ItemCondition(String dbValue) {
        this.dbValue = dbValue;
    }

    public String getDbValue() {
        return dbValue;
    }

    public static Optional<ItemCondition> fromDbValue(String value) {
        if (value == null) return Optional.empty();
        for (ItemCondition condition : values()) {
            if (condition.dbValue.equals(value)) {
                return Optional.of(condition);
            }
        }
        return Optional.empty();
    }
}
