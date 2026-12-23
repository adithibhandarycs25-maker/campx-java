package com.campx.model.user;

/**
 * Administrator account with moderation privileges. Protected from suspension via the moderation API.
 */
public class AdminUser extends User {

    public AdminUser(
            String id,
            String email,
            String name,
            String studentId,
            String college,
            String passwordHash,
            boolean emailVerified,
            String suspendedAt,
            String suspensionReason,
            String securityQuestion,
            String securityAnswerHash,
            String createdAt
    ) {
        super(id, email, name, studentId, college, passwordHash, emailVerified,
                suspendedAt, suspensionReason, securityQuestion, securityAnswerHash, createdAt);
    }

    @Override
    public boolean isAdmin() {
        return true;
    }

    @Override
    public boolean canModerate() {
        return true;
    }

    @Override
    public boolean canBeSuspended() {
        return false;
    }
}
