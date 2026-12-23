package com.campx.dao;

import com.campx.config.AppProperties;
import com.campx.config.DatabaseConnectionManager;
import com.campx.exception.ConflictException;
import com.campx.exception.DatabaseAccessException;
import com.campx.model.user.User;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/**
 * JDBC DAO for the {@code users} table using {@link PreparedStatement}.
 */
@Repository
public class UserDao implements com.campx.dao.Repository<User, String> {

    private static final String BASE_SELECT = """
            SELECT id, email, name, student_id, college, password_hash, email_verified,
                   is_admin, suspended_at, suspension_reason, security_question,
                   security_answer_hash, created_at
            FROM users
            """;

    private final DatabaseConnectionManager db;
    private final AppProperties properties;

    public UserDao(DatabaseConnectionManager db, AppProperties properties) {
        this.db = db;
        this.properties = properties;
    }

    @Override
    public Optional<User> findById(String id) {
        return db.executeRead(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(BASE_SELECT + " WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapUser(rs)) : Optional.empty();
                }
            }
        });
    }

    public Optional<User> findByEmail(String email) {
        return db.executeRead(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(BASE_SELECT + " WHERE email = ?")) {
                ps.setString(1, email);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapUser(rs)) : Optional.empty();
                }
            }
        });
    }

    public void insert(
            String id,
            String email,
            String name,
            String studentId,
            String college,
            String passwordHash,
            String securityQuestion,
            String securityAnswerHash,
            String createdAt
    ) {
        boolean isAdmin = properties.isConfiguredAdmin(email);
        db.executeWrite(conn -> {
            String sql = """
                    INSERT INTO users (
                        id, email, name, student_id, college, password_hash, email_verified,
                        is_admin, security_question, security_answer_hash, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?, 1, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.setString(2, email);
                ps.setString(3, name);
                ps.setString(4, studentId);
                ps.setString(5, college);
                ps.setString(6, passwordHash);
                ps.setInt(7, isAdmin ? 1 : 0);
                ps.setString(8, securityQuestion);
                ps.setString(9, securityAnswerHash);
                ps.setString(10, createdAt);
                ps.executeUpdate();
                return null;
            } catch (SQLException ex) {
                String msg = ex.getMessage() == null ? "" : ex.getMessage();
                if (msg.contains("UNIQUE constraint failed")) {
                    throw new ConflictException("An account with this email already exists.");
                }
                throw new DatabaseAccessException("Could not create user account.", ex);
            }
        });
    }

    public void updatePassword(String userId, String passwordHash) {
        db.executeWrite(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET password_hash = ? WHERE id = ?")) {
                ps.setString(1, passwordHash);
                ps.setString(2, userId);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void updateRecoveryQuestion(String userId, String question, String answerHash) {
        db.executeWrite(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE users SET security_question = ?, security_answer_hash = ? WHERE id = ?")) {
                ps.setString(1, question);
                ps.setString(2, answerHash);
                ps.setString(3, userId);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void suspend(String userId, String suspendedAt, String reason) {
        db.executeWrite(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE users SET suspended_at = ?, suspension_reason = ? WHERE id = ?")) {
                ps.setString(1, suspendedAt);
                ps.setString(2, reason);
                ps.setString(3, userId);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void restore(String userId) {
        db.executeWrite(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE users SET suspended_at = NULL, suspension_reason = NULL WHERE id = ?")) {
                ps.setString(1, userId);
                ps.executeUpdate();
                return null;
            }
        });
    }

    private User mapUser(ResultSet rs) throws SQLException {
        String email = rs.getString("email");
        boolean effectiveAdmin = rs.getInt("is_admin") != 0 || properties.isConfiguredAdmin(email);
        return User.create(
                rs.getString("id"),
                email,
                rs.getString("name"),
                rs.getString("student_id"),
                rs.getString("college"),
                rs.getString("password_hash"),
                rs.getInt("email_verified") != 0,
                effectiveAdmin,
                rs.getString("suspended_at"),
                rs.getString("suspension_reason"),
                rs.getString("security_question"),
                rs.getString("security_answer_hash"),
                rs.getString("created_at")
        );
    }
}
