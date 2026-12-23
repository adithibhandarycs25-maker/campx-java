package com.campx.model.dto;

import com.campx.model.user.User;

public record UserView(
        String id,
        String email,
        String name,
        String studentId,
        String college,
        boolean emailVerified,
        boolean isAdmin,
        String securityQuestion
) {
    public static UserView from(User user, boolean effectiveAdmin) {
        return new UserView(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getStudentId(),
                user.getCollege(),
                user.isEmailVerified(),
                effectiveAdmin,
                user.getSecurityQuestion() == null ? "" : user.getSecurityQuestion()
        );
    }
}
