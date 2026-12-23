package com.campx.model.enums;

import java.util.Optional;

public enum RecoveryQuestion {
    FIRST_SCHOOL("What is the name of your first school?"),
    CHILDHOOD_NICKNAME("What was your childhood nickname?"),
    BIRTH_CITY("What city were you born in?");

    private final String prompt;

    RecoveryQuestion(String prompt) {
        this.prompt = prompt;
    }

    public String getPrompt() {
        return prompt;
    }

    public static Optional<RecoveryQuestion> fromPrompt(String value) {
        if (value == null) return Optional.empty();
        String trimmed = value.trim();
        for (RecoveryQuestion q : values()) {
            if (q.prompt.equals(trimmed)) {
                return Optional.of(q);
            }
        }
        return Optional.empty();
    }
}
