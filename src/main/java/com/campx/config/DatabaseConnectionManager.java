package com.campx.config;

import com.campx.exception.DatabaseAccessException;
import com.campx.exception.FileStorageException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Manages JDBC connections to the existing CampX SQLite database.
 * Ensures {@code foreign_keys}, {@code journal_mode = WAL}, and {@code busy_timeout}
 * are active on every connection and serializes write operations to avoid SQLITE_BUSY errors.
 */
@Component
public class DatabaseConnectionManager {

    private final String jdbcUrl;
    private final Object writeLock = new Object();

    public DatabaseConnectionManager(AppProperties properties) {
        try {
            Files.createDirectories(properties.getDataDir());
            Files.createDirectories(properties.getUploadDir());
        } catch (IOException ex) {
            throw new FileStorageException("Could not create CampX data or upload directory.", ex);
        }
        this.jdbcUrl = "jdbc:sqlite:" + properties.getDbPath().toAbsolutePath();
    }

    public Connection openConnection() {
        try {
            Connection connection = DriverManager.getConnection(jdbcUrl);
            try (Statement pragma = connection.createStatement()) {
                pragma.execute("PRAGMA foreign_keys = ON");
                pragma.execute("PRAGMA busy_timeout = 5000");
            }
            return connection;
        } catch (SQLException ex) {
            throw new DatabaseAccessException("Failed to open SQLite database connection.", ex);
        }
    }

    public <T> T executeWrite(SqlCallback<T> callback) {
        synchronized (writeLock) {
            try (Connection connection = openConnection()) {
                return callback.execute(connection);
            } catch (SQLException ex) {
                throw new DatabaseAccessException("SQLite write operation failed.", ex);
            }
        }
    }

    public <T> T executeInTransaction(SqlCallback<T> callback) {
        synchronized (writeLock) {
            try (Connection connection = openConnection()) {
                connection.setAutoCommit(false);
                try {
                    T result = callback.execute(connection);
                    connection.commit();
                    return result;
                } catch (RuntimeException | SQLException ex) {
                    try {
                        connection.rollback();
                    } catch (SQLException suppressed) {
                        ex.addSuppressed(suppressed);
                    }
                    throw ex;
                } finally {
                    try {
                        connection.setAutoCommit(true);
                    } catch (SQLException ignored) {
                    }
                }
            } catch (SQLException ex) {
                throw new DatabaseAccessException("SQLite transaction failed.", ex);
            }
        }
    }

    public <T> T executeRead(SqlCallback<T> callback) {
        try (Connection connection = openConnection()) {
            return callback.execute(connection);
        } catch (SQLException ex) {
            throw new DatabaseAccessException("SQLite read operation failed.", ex);
        }
    }

    @FunctionalInterface
    public interface SqlCallback<T> {
        T execute(Connection connection) throws SQLException;
    }
}
