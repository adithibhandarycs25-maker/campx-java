package com.campx.model.enums;

import java.util.Optional;

public enum RequestStatus {
    PENDING("pending"),
    ACCEPTED("accepted"),
    HANDED_OVER("handed_over"),
    COMPLETED("completed"),
    REJECTED("rejected"),
    CANCELLED("cancelled"),
    DISPUTED("disputed");

    private final String dbValue;

    RequestStatus(String dbValue) {
        this.dbValue = dbValue;
    }

    public String getDbValue() {
        return dbValue;
    }

    public boolean isDisputable() {
        return this == PENDING || this == ACCEPTED || this == HANDED_OVER;
    }

    public boolean holdsDates() {
        return this == ACCEPTED || this == HANDED_OVER;
    }

    public static Optional<RequestStatus> fromDbValue(String value) {
        if (value == null) return Optional.empty();
        for (RequestStatus status : values()) {
            if (status.dbValue.equals(value)) {
                return Optional.of(status);
            }
        }
        return Optional.empty();
    }
}
