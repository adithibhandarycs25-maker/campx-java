package com.campx.dao;

import com.campx.config.DatabaseConnectionManager;
import com.campx.model.dto.BookedDateRange;
import com.campx.model.enums.ListingType;
import com.campx.model.enums.RequestRole;
import com.campx.model.enums.RequestStatus;
import com.campx.model.request.ExchangeRequest;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for the {@code requests} table using {@link PreparedStatement}.
 */
@Repository
public class RequestDao implements com.campx.dao.Repository<ExchangeRequest, String> {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};

    private final DatabaseConnectionManager db;
    private final ObjectMapper objectMapper;

    public RequestDao(DatabaseConnectionManager db, ObjectMapper objectMapper) {
        this.db = db;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<ExchangeRequest> findById(String id) {
        return db.executeRead(conn -> queryOne(
                conn,
                "SELECT * FROM requests WHERE id = ?",
                rs -> mapBaseRequest(rs),
                id
        ));
    }

    public Optional<String> findIdByRequesterAndIdempotencyKey(String requesterId, String idempotencyKey) {
        return db.executeRead(conn -> queryOne(
                conn,
                "SELECT id FROM requests WHERE requester_id = ? AND idempotency_key = ?",
                rs -> rs.getString("id"),
                requesterId,
                idempotencyKey
        ));
    }

    public int countActiveForListing(String listingId) {
        return db.executeRead(conn -> {
            String sql = "SELECT COUNT(*) AS count FROM requests WHERE listing_id = ? AND status IN ('accepted', 'handed_over')";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, listingId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt("count") : 0;
                }
            }
        });
    }

    public List<BookedDateRange> findBookedDates(String listingId) {
        String sql = """
                SELECT start_date, end_date
                FROM requests
                WHERE listing_id = ? AND status IN ('accepted', 'handed_over')
                ORDER BY start_date
                """;
        return db.executeRead(conn -> queryList(
                conn,
                sql,
                rs -> new BookedDateRange(rs.getString("start_date"), rs.getString("end_date")),
                listingId
        ));
    }

    public void insert(
            String id,
            String listingId,
            String ownerId,
            String requesterId,
            ListingType type,
            String startDate,
            String endDate,
            int fee,
            int deposit,
            String message,
            String idempotencyKey,
            String createdAt
    ) {
        db.executeWrite(conn -> {
            String sql = """
                    INSERT INTO requests (
                        id, listing_id, owner_id, requester_id, type,
                        start_date, end_date, fee, deposit, message, idempotency_key, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.setString(2, listingId);
                ps.setString(3, ownerId);
                ps.setString(4, requesterId);
                ps.setString(5, type.getDbValue());
                ps.setString(6, startDate);
                ps.setString(7, endDate);
                ps.setInt(8, fee);
                ps.setInt(9, deposit);
                ps.setString(10, message);
                ps.setString(11, idempotencyKey);
                ps.setString(12, createdAt);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public List<ExchangeRequest> findByRole(String userId, RequestRole role) {
        String sql = """
                SELECT r.*, l.title, l.images, owner.name AS owner_name, requester.name AS requester_name
                FROM requests r
                JOIN listings l ON l.id = r.listing_id
                JOIN users owner ON owner.id = r.owner_id
                JOIN users requester ON requester.id = r.requester_id
                WHERE %s = ?
                ORDER BY r.created_at DESC
                LIMIT 50
                """.formatted(role.getColumnName());
        return db.executeRead(conn -> queryList(conn, sql, this::mapJoinedRequest, userId));
    }

    public List<ExchangeRequest> findDisputedReports() {
        String sql = """
                SELECT r.*, l.title, l.images, l.active AS listing_active,
                       owner.name AS owner_name, owner.email AS owner_email,
                       requester.name AS requester_name, requester.email AS requester_email
                FROM requests r
                JOIN listings l ON l.id = r.listing_id
                JOIN users owner ON owner.id = r.owner_id
                JOIN users requester ON requester.id = r.requester_id
                WHERE r.status = 'disputed'
                ORDER BY r.created_at DESC
                LIMIT 100
                """;
        return db.executeRead(conn -> queryList(conn, sql, this::mapReportRequest));
    }

    public boolean hasActiveSaleConflict(String listingId, String excludeRequestId) {
        return db.executeRead(conn -> hasActiveSaleConflict(conn, listingId, excludeRequestId));
    }

    public boolean hasDateOverlapConflict(String listingId, String excludeRequestId, String startDate, String endDate) {
        return db.executeRead(conn -> hasDateOverlapConflict(conn, listingId, excludeRequestId, startDate, endDate));
    }

    public void acceptRequestTransactional(ExchangeRequest request) {
        db.executeInTransaction(conn -> {
            if (request.getType() == ListingType.SALE) {
                if (hasActiveSaleConflict(conn, request.getListingId(), request.getId())) {
                    throw new com.campx.exception.ConflictException(
                            "Another purchase request is already in progress for this listing.");
                }
            } else if (request.getStartDate() != null) {
                if (hasDateOverlapConflict(conn, request.getListingId(), request.getId(),
                        request.getStartDate(), request.getEndDate())) {
                    throw new com.campx.exception.ConflictException("Those dates are no longer available.");
                }
            }
            try (PreparedStatement ps = conn.prepareStatement("UPDATE requests SET status = 'accepted' WHERE id = ?")) {
                ps.setString(1, request.getId());
                ps.executeUpdate();
            }
            return null;
        });
    }

    public void updateStatus(String requestId, RequestStatus status) {
        db.executeWrite(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE requests SET status = ? WHERE id = ?")) {
                ps.setString(1, status.getDbValue());
                ps.setString(2, requestId);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void confirmHandover(String requestId, boolean isOwner) {
        String myCol = isOwner ? "owner_handover" : "requester_handover";
        String otherCol = isOwner ? "requester_handover" : "owner_handover";
        String sql = "UPDATE requests SET " + myCol + " = 1, "
                + "status = CASE WHEN " + otherCol + " = 1 THEN 'handed_over' ELSE status END WHERE id = ?";
        db.executeWrite(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, requestId);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void confirmReturn(ExchangeRequest request, boolean isOwner) {
        String myCol = isOwner ? "owner_return" : "requester_return";
        String otherCol = isOwner ? "requester_return" : "owner_return";
        String sql = "UPDATE requests SET " + myCol + " = 1, "
                + "status = CASE WHEN " + otherCol + " = 1 THEN 'completed' ELSE status END WHERE id = ?";
        db.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, request.getId());
                ps.executeUpdate();
            }
            if (request.getType() == ListingType.SALE && request.getStatus() != RequestStatus.COMPLETED) {
                Optional<String> status = queryOne(
                        conn,
                        "SELECT status FROM requests WHERE id = ?",
                        rs -> rs.getString("status"),
                        request.getId()
                );
                if (status.isPresent() && RequestStatus.COMPLETED.getDbValue().equals(status.get())) {
                    try (PreparedStatement ps = conn.prepareStatement("UPDATE listings SET active = 0 WHERE id = ?")) {
                        ps.setString(1, request.getListingId());
                        ps.executeUpdate();
                    }
                }
            }
            return null;
        });
    }

    public void reportDamage(String requestId, String damageNotes) {
        db.executeWrite(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE requests SET status = 'disputed', damage_notes = ? WHERE id = ?")) {
                ps.setString(1, damageNotes);
                ps.setString(2, requestId);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void openDispute(String requestId, String reason) {
        db.executeWrite(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE requests SET status = 'disputed', dispute_reason = ? WHERE id = ?")) {
                ps.setString(1, reason);
                ps.setString(2, requestId);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void resolveReportTransactional(
            ExchangeRequest report,
            RequestStatus targetStatus,
            String note,
            String resolvedAt,
            String adminId,
            boolean deactivateListing
    ) {
        db.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE requests SET status = ?, admin_note = ?, resolved_at = ?, resolved_by = ? WHERE id = ?")) {
                ps.setString(1, targetStatus.getDbValue());
                ps.setString(2, note);
                ps.setString(3, resolvedAt);
                ps.setString(4, adminId);
                ps.setString(5, report.getId());
                ps.executeUpdate();
            }
            if (deactivateListing) {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE listings SET active = 0 WHERE id = ?")) {
                    ps.setString(1, report.getListingId());
                    ps.executeUpdate();
                }
            }
            return null;
        });
    }

    private boolean hasActiveSaleConflict(Connection conn, String listingId, String excludeRequestId) throws SQLException {
        String sql = "SELECT id FROM requests WHERE listing_id = ? AND id != ? AND status IN ('accepted', 'handed_over')";
        return queryOne(conn, sql, rs -> rs.getString("id"), listingId, excludeRequestId).isPresent();
    }

    private boolean hasDateOverlapConflict(
            Connection conn, String listingId, String excludeRequestId, String startDate, String endDate
    ) throws SQLException {
        String sql = """
                SELECT id FROM requests
                WHERE listing_id = ? AND id != ? AND status IN ('accepted', 'handed_over')
                  AND start_date <= ? AND end_date >= ?
                """;
        return queryOne(conn, sql, rs -> rs.getString("id"), listingId, excludeRequestId, endDate, startDate).isPresent();
    }

    private <T> Optional<T> queryOne(Connection conn, String sql, RowMapper<T> mapper, Object... params)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper.mapRow(rs)) : Optional.empty();
            }
        }
    }

    private <T> List<T> queryList(Connection conn, String sql, RowMapper<T> mapper, Object... params)
            throws SQLException {
        List<T> results = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapper.mapRow(rs));
                }
            }
        }
        return results;
    }

    private ExchangeRequest mapBaseRequest(ResultSet rs) throws SQLException {
        return buildRequest(rs, null, List.of(), null, null, null, null, null);
    }

    private ExchangeRequest mapJoinedRequest(ResultSet rs) throws SQLException {
        return buildRequest(
                rs,
                rs.getString("title"),
                deserializeImages(rs.getString("images")),
                null,
                rs.getString("owner_name"),
                null,
                rs.getString("requester_name"),
                null
        );
    }

    private ExchangeRequest mapReportRequest(ResultSet rs) throws SQLException {
        return buildRequest(
                rs,
                rs.getString("title"),
                deserializeImages(rs.getString("images")),
                rs.getInt("listing_active") != 0,
                rs.getString("owner_name"),
                rs.getString("owner_email"),
                rs.getString("requester_name"),
                rs.getString("requester_email")
        );
    }

    private ExchangeRequest buildRequest(
            ResultSet rs,
            String listingTitle,
            List<String> listingImages,
            Boolean listingActive,
            String ownerName,
            String ownerEmail,
            String requesterName,
            String requesterEmail
    ) throws SQLException {
        return new ExchangeRequest(
                rs.getString("id"),
                rs.getString("listing_id"),
                rs.getString("owner_id"),
                rs.getString("requester_id"),
                ListingType.fromDbValue(rs.getString("type")).orElse(ListingType.FREE),
                RequestStatus.fromDbValue(rs.getString("status")).orElse(RequestStatus.PENDING),
                rs.getString("start_date"),
                rs.getString("end_date"),
                rs.getInt("fee"),
                rs.getInt("deposit"),
                rs.getString("message"),
                rs.getString("idempotency_key"),
                rs.getInt("owner_handover") != 0,
                rs.getInt("requester_handover") != 0,
                rs.getInt("owner_return") != 0,
                rs.getInt("requester_return") != 0,
                rs.getString("damage_notes"),
                rs.getString("dispute_reason"),
                rs.getString("admin_note"),
                rs.getString("resolved_at"),
                rs.getString("resolved_by"),
                rs.getString("created_at"),
                listingTitle,
                listingImages,
                listingActive,
                ownerName,
                ownerEmail,
                requesterName,
                requesterEmail
        );
    }

    private List<String> deserializeImages(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, STRING_LIST);
        } catch (Exception ex) {
            return List.of();
        }
    }
}
