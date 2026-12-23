package com.campx.dao;

import com.campx.config.DatabaseConnectionManager;
import com.campx.model.dto.PagedResult;
import com.campx.model.enums.ItemCondition;
import com.campx.model.enums.ListingCategory;
import com.campx.model.enums.ListingType;
import com.campx.model.enums.SortOrder;
import com.campx.model.listing.Listing;
import com.campx.model.listing.ListingFactory;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for the {@code listings} table using {@link PreparedStatement}.
 */
@Repository
public class ListingDao implements com.campx.dao.Repository<Listing, String> {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};

    private final DatabaseConnectionManager db;
    private final ObjectMapper objectMapper;

    public ListingDao(DatabaseConnectionManager db, ObjectMapper objectMapper) {
        this.db = db;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<Listing> findById(String id) {
        String sql = """
                SELECT l.*, u.name AS owner_name
                FROM listings l
                JOIN users u ON u.id = l.owner_id
                WHERE l.id = ?
                """;
        return db.executeRead(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapListing(rs)) : Optional.empty();
                }
            }
        });
    }

    public Optional<Listing> findActiveById(String id) {
        String sql = """
                SELECT l.*, u.name AS owner_name
                FROM listings l
                JOIN users u ON u.id = l.owner_id
                WHERE l.id = ? AND l.active = 1
                """;
        return db.executeRead(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapListing(rs)) : Optional.empty();
                }
            }
        });
    }

    public PagedResult<Listing> findBrowse(
            ListingType type,
            ListingCategory category,
            String query,
            SortOrder sortOrder,
            int page,
            int limit
    ) {
        StringBuilder where = new StringBuilder("l.active = 1 AND u.suspended_at IS NULL");
        List<Object> params = new ArrayList<>();

        if (type != null) {
            where.append(" AND l.type = ?");
            params.add(type.getDbValue());
        }
        if (category != null) {
            where.append(" AND l.category = ?");
            params.add(category.getDbValue());
        }
        if (query != null && !query.isEmpty()) {
            where.append(" AND (l.title LIKE ? OR l.description LIKE ?)");
            String pattern = "%" + query + "%";
            params.add(pattern);
            params.add(pattern);
        }

        String countSql = "SELECT COUNT(*) AS count FROM listings l JOIN users u ON u.id = l.owner_id WHERE " + where;
        String selectSql = "SELECT l.*, u.name AS owner_name FROM listings l JOIN users u ON u.id = l.owner_id WHERE "
                + where + " ORDER BY " + sortOrder.getOrderByClause() + " LIMIT ? OFFSET ?";

        return db.executeRead(conn -> {
            int total;
            try (PreparedStatement countPs = conn.prepareStatement(countSql)) {
                bindParams(countPs, params);
                try (ResultSet rs = countPs.executeQuery()) {
                    total = rs.next() ? rs.getInt("count") : 0;
                }
            }
            List<Listing> items = new ArrayList<>();
            try (PreparedStatement selectPs = conn.prepareStatement(selectSql)) {
                bindParams(selectPs, params);
                selectPs.setInt(params.size() + 1, limit);
                selectPs.setInt(params.size() + 2, (page - 1) * limit);
                try (ResultSet rs = selectPs.executeQuery()) {
                    while (rs.next()) {
                        items.add(mapListing(rs));
                    }
                }
            }
            return new PagedResult<>(items, total);
        });
    }

    public void insert(
            String id,
            String ownerId,
            String title,
            String description,
            ListingCategory category,
            ListingType type,
            int price,
            int deposit,
            ItemCondition condition,
            String pickupLocation,
            List<String> images,
            String createdAt
    ) {
        String imagesJson = serializeImages(images);
        db.executeWrite(conn -> {
            String sql = """
                    INSERT INTO listings (
                        id, owner_id, title, description, category, type,
                        price, deposit, condition, pickup_location, images, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.setString(2, ownerId);
                ps.setString(3, title);
                ps.setString(4, description);
                ps.setString(5, category.getDbValue());
                ps.setString(6, type.getDbValue());
                ps.setInt(7, price);
                ps.setInt(8, deposit);
                ps.setString(9, condition.getDbValue());
                ps.setString(10, pickupLocation);
                ps.setString(11, imagesJson);
                ps.setString(12, createdAt);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void deactivate(String id) {
        db.executeWrite(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE listings SET active = 0 WHERE id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void hide(String id, String hiddenAt, String reason) {
        db.executeWrite(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE listings SET active = 0, hidden_at = ?, hidden_reason = ? WHERE id = ?")) {
                ps.setString(1, hiddenAt);
                ps.setString(2, reason);
                ps.setString(3, id);
                ps.executeUpdate();
                return null;
            }
        });
    }

    private void bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    private Listing mapListing(ResultSet rs) throws SQLException {
        ListingType type = ListingType.fromDbValue(rs.getString("type")).orElse(ListingType.FREE);
        ListingCategory category = ListingCategory.fromDbValue(rs.getString("category")).orElse(ListingCategory.OTHER);
        ItemCondition condition = ItemCondition.fromDbValue(rs.getString("condition")).orElse(ItemCondition.GOOD);
        return ListingFactory.create(
                type,
                rs.getString("id"),
                rs.getString("owner_id"),
                rs.getString("owner_name"),
                rs.getString("title"),
                rs.getString("description"),
                category,
                rs.getInt("price"),
                rs.getInt("deposit"),
                condition,
                rs.getString("pickup_location"),
                deserializeImages(rs.getString("images")),
                rs.getInt("max_rental_days"),
                rs.getInt("active") != 0,
                rs.getString("hidden_at"),
                rs.getString("hidden_reason"),
                rs.getString("created_at")
        );
    }

    private String serializeImages(List<String> images) {
        try {
            return objectMapper.writeValueAsString(images == null ? List.of() : images);
        } catch (Exception ex) {
            return "[]";
        }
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
