package com.campx.model.base;

/**
 * Generic contract for domain entities that carry an identifier.
 *
 * @param <ID> identifier type
 */
public interface Identifiable<ID> {
    ID getId();
}
