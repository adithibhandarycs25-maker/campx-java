package com.campx.dao;

import java.util.Optional;

/**
 * Generic repository contract implemented by JDBC DAOs.
 *
 * @param <T>  entity type
 * @param <ID> identifier type
 */
public interface Repository<T, ID> {
    Optional<T> findById(ID id);
}
