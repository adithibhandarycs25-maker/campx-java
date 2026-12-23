package com.campx.model.user;

/**
 * Standard BMSCE student account. Cannot access moderation tools and may be suspended by an admin.
 */
public class StudentUser extends User {

    public StudentUser(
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
        return false;
    }

    @Override
    public boolean canModerate() {
        return false;
    }

    @Override
    public boolean canBeSuspended() {
        return true;
    }
}
