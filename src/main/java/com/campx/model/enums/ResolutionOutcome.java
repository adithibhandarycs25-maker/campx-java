package com.campx.model.enums;

import java.util.Optional;

public enum ResolutionOutcome {
    COMPLETED("completed", RequestStatus.COMPLETED),
    CANCELLED("cancelled", RequestStatus.CANCELLED);

    private final String paramValue;
    private final RequestStatus targetStatus;

    ResolutionOutcome(String paramValue, RequestStatus targetStatus) {
        this.paramValue = paramValue;
        this.targetStatus = targetStatus;
    }

    public RequestStatus getTargetStatus() {
        return targetStatus;
    }

    public static Optional<ResolutionOutcome> fromParam(String value) {
        if (COMPLETED.paramValue.equals(value)) return Optional.of(COMPLETED);
        if (CANCELLED.paramValue.equals(value)) return Optional.of(CANCELLED);
        return Optional.empty();
    }
}
