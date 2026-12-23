package com.campx.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Initializes and migrates the SQLite schema in place to match {@code server.js initDatabase(db)} exactly.
 * Safe to run against an existing CampX database without data loss.
 */
@Component
public class DatabaseInitializer {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private record ColumnMigration(String table, String column, String definition) {}

    private static final List<ColumnMigration> MIGRATIONS = List.of(
            new ColumnMigration("users", "is_admin", "INTEGER NOT NULL DEFAULT 0"),
            new ColumnMigration("users", "suspended_at", "TEXT"),
            new ColumnMigration("users", "suspension_reason", "TEXT"),
            new ColumnMigration("users", "security_question", "TEXT"),
            new ColumnMigration("users", "security_answer_hash", "TEXT"),
            new ColumnMigration("listings", "hidden_at", "TEXT"),
            new ColumnMigration("listings", "hidden_reason", "TEXT"),
            new ColumnMigration("requests", "admin_note", "TEXT"),
            new ColumnMigration("requests", "resolved_at", "TEXT"),
            new ColumnMigration("requests", "resolved_by", "TEXT")
    );

    private final DatabaseConnectionManager db;
    private final AppProperties properties;

    public DatabaseInitializer(DatabaseConnectionManager db, AppProperties properties) {
        this.db = db;
        this.properties = properties;
    }

    @PostConstruct
    public void initialize() {
        db.executeWrite(conn -> {
            createSchema(conn);
            backfillVerifiedUsers(conn);
            applyColumnMigrations(conn);
            seedAdmins(conn);
            return null;
        });
        log.info("SQLite database ready: {}", properties.getDbPath());
        if (!properties.getAdminEmails().isEmpty()) {
            log.info("Admin access configured for {} account(s).", properties.getAdminEmails().size());
        }
    }

    private void createSchema(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA journal_mode = WAL");
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS users (
                      id TEXT PRIMARY KEY,
                      email TEXT NOT NULL UNIQUE,
                      name TEXT NOT NULL,
                      student_id TEXT NOT NULL,
                      college TEXT NOT NULL,
                      password_hash TEXT NOT NULL,
                      email_verified INTEGER NOT NULL DEFAULT 0,
                      verification_token_hash TEXT,
                      verification_expires TEXT,
                      is_admin INTEGER NOT NULL DEFAULT 0,
                      suspended_at TEXT,
                      suspension_reason TEXT,
                      security_question TEXT,
                      security_answer_hash TEXT,
                      created_at TEXT NOT NULL
                    )""");
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS listings (
                      id TEXT PRIMARY KEY,
                      owner_id TEXT NOT NULL REFERENCES users(id),
                      title TEXT NOT NULL,
                      description TEXT NOT NULL DEFAULT '',
                      category TEXT NOT NULL,
                      type TEXT NOT NULL CHECK(type IN ('free', 'rent', 'sale')),
                      price INTEGER NOT NULL DEFAULT 0,
                      deposit INTEGER NOT NULL DEFAULT 0,
                      condition TEXT NOT NULL,
                      pickup_location TEXT NOT NULL DEFAULT '',
                      images TEXT NOT NULL DEFAULT '[]',
                      max_rental_days INTEGER NOT NULL DEFAULT 30,
                      active INTEGER NOT NULL DEFAULT 1,
                      hidden_at TEXT,
                      hidden_reason TEXT,
                      created_at TEXT NOT NULL
                    )""");
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS requests (
                      id TEXT PRIMARY KEY,
                      listing_id TEXT NOT NULL REFERENCES listings(id),
                      owner_id TEXT NOT NULL REFERENCES users(id),
                      requester_id TEXT NOT NULL REFERENCES users(id),
                      type TEXT NOT NULL CHECK(type IN ('free', 'rent', 'sale')),
                      status TEXT NOT NULL DEFAULT 'pending',
                      start_date TEXT,
                      end_date TEXT,
                      fee INTEGER NOT NULL DEFAULT 0,
                      deposit INTEGER NOT NULL DEFAULT 0,
                      message TEXT NOT NULL DEFAULT '',
                      idempotency_key TEXT NOT NULL,
                      owner_handover INTEGER NOT NULL DEFAULT 0,
                      requester_handover INTEGER NOT NULL DEFAULT 0,
                      owner_return INTEGER NOT NULL DEFAULT 0,
                      requester_return INTEGER NOT NULL DEFAULT 0,
                      damage_notes TEXT,
                      dispute_reason TEXT,
                      admin_note TEXT,
                      resolved_at TEXT,
                      resolved_by TEXT,
                      created_at TEXT NOT NULL,
                      UNIQUE(requester_id, idempotency_key)
                    )""");
            stmt.execute("CREATE INDEX IF NOT EXISTS listings_active_created ON listings(active, created_at)");
            stmt.execute("CREATE INDEX IF NOT EXISTS listings_owner ON listings(owner_id)");
            stmt.execute("CREATE INDEX IF NOT EXISTS requests_owner_status ON requests(owner_id, status)");
            stmt.execute("CREATE INDEX IF NOT EXISTS requests_requester_status ON requests(requester_id, status)");
            stmt.execute("CREATE INDEX IF NOT EXISTS requests_listing_dates ON requests(listing_id, status, start_date, end_date)");
        }
    }

    private void backfillVerifiedUsers(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("UPDATE users SET email_verified = 1, verification_token_hash = NULL, verification_expires = NULL WHERE email_verified = 0");
        }
    }

    private void applyColumnMigrations(Connection conn) throws SQLException {
        for (ColumnMigration migration : MIGRATIONS) {
            Set<String> columns = existingColumns(conn, migration.table());
            if (!columns.contains(migration.column())) {
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("ALTER TABLE " + migration.table() + " ADD COLUMN "
                            + migration.column() + " " + migration.definition());
                }
            }
        }
    }

    private Set<String> existingColumns(Connection conn, String table) throws SQLException {
        Set<String> names = new HashSet<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                names.add(rs.getString("name"));
            }
        }
        return names;
    }

    private void seedAdmins(Connection conn) throws SQLException {
        if (properties.getAdminEmails().isEmpty()) {
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET is_admin = 1 WHERE email = ?")) {
            for (String email : properties.getAdminEmails()) {
                ps.setString(1, email);
                ps.executeUpdate();
            }
        }
    }
}
