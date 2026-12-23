package com.campx.model.user;

import com.campx.model.base.BaseEntity;

/**
 * Abstract base class representing a CampX user account.
 * Subclasses ({@link StudentUser}, {@link AdminUser}) define moderation
 * and suspension privileges polymorphically.
 */
public abstract class User extends BaseEntity {

    private final String email;
    private final String name;
    private final String studentId;
    private final String college;
    private final String passwordHash;
    private final boolean emailVerified;
    private final String suspendedAt;
    private final String suspensionReason;
    private final String securityQuestion;
    private final String securityAnswerHash;

    protected User(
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
        super(id, createdAt);
        this.email = email;
        this.name = name;
        this.studentId = studentId;
        this.college = college;
        this.passwordHash = passwordHash;
        this.emailVerified = emailVerified;
        this.suspendedAt = suspendedAt;
        this.suspensionReason = suspensionReason;
        this.securityQuestion = securityQuestion;
        this.securityAnswerHash = securityAnswerHash;
    }

    public abstract boolean isAdmin();

    public abstract boolean canModerate();

    public abstract boolean canBeSuspended();

    public boolean isSuspended() {
        return suspendedAt != null && !suspendedAt.isBlank();
    }

    public String getEmail() {
        return email;
    }

    public String getName() {
        return name;
    }

    public String getStudentId() {
        return studentId;
    }

    public String getCollege() {
        return college;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public String getSuspendedAt() {
        return suspendedAt;
    }

    public String getSuspensionReason() {
        return suspensionReason;
    }

    public String getSecurityQuestion() {
        return securityQuestion;
    }

    public String getSecurityAnswerHash() {
        return securityAnswerHash;
    }

    public static User create(
            String id,
            String email,
            String name,
            String studentId,
            String college,
            String passwordHash,
            boolean emailVerified,
            boolean admin,
            String suspendedAt,
            String suspensionReason,
            String securityQuestion,
            String securityAnswerHash,
            String createdAt
    ) {
        if (admin) {
            return new AdminUser(id, email, name, studentId, college, passwordHash, emailVerified,
                    suspendedAt, suspensionReason, securityQuestion, securityAnswerHash, createdAt);
        }
        return new StudentUser(id, email, name, studentId, college, passwordHash, emailVerified,
                suspendedAt, suspensionReason, securityQuestion, securityAnswerHash, createdAt);
    }
}
