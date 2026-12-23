package com.campx.model.enums;

public enum SortOrder {
    NEWEST("new", "l.created_at DESC"),
    PRICE_LOW("low", "l.price ASC, l.created_at DESC"),
    PRICE_HIGH("high", "l.price DESC, l.created_at DESC");

    private final String queryParam;
    private final String orderByClause;

    SortOrder(String queryParam, String orderByClause) {
        this.queryParam = queryParam;
        this.orderByClause = orderByClause;
    }

    public String getOrderByClause() {
        return orderByClause;
    }

    public static SortOrder fromQueryParam(String value) {
        if (PRICE_LOW.queryParam.equals(value)) return PRICE_LOW;
        if (PRICE_HIGH.queryParam.equals(value)) return PRICE_HIGH;
        return NEWEST;
    }
}
