package com.campx.model.base;

import java.util.Objects;

/**
 * Abstract superclass for persisted CampX domain entities.
 * Encapsulates common identifier and creation timestamp state.
 */
public abstract class BaseEntity implements Identifiable<String> {

    private final String id;
    private final String createdAt;

    protected BaseEntity(String id, String createdAt) {
        this.id = Objects.requireNonNull(id, "Entity id must not be null");
        this.createdAt = createdAt;
    }

    @Override
    public String getId() {
        return id;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BaseEntity that = (BaseEntity) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
