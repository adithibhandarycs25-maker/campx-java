package com.campx.model.enums;

import java.util.Optional;

public enum RequestRole {
    REQUESTER("requester", "r.requester_id"),
    OWNER("owner", "r.owner_id");

    private final String paramValue;
    private final String columnName;

    RequestRole(String paramValue, String columnName) {
        this.paramValue = paramValue;
        this.columnName = columnName;
    }

    public String getColumnName() {
        return columnName;
    }

    public static Optional<RequestRole> fromParam(String value) {
        if (REQUESTER.paramValue.equals(value)) return Optional.of(REQUESTER);
        if (OWNER.paramValue.equals(value)) return Optional.of(OWNER);
        return Optional.empty();
    }
}
