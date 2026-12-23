package com.campx.dao;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Generic functional interface mapping a JDBC {@link ResultSet} row to a domain object.
 *
 * @param <T> target domain type
 */
@FunctionalInterface
public interface RowMapper<T> {
    T mapRow(ResultSet rs) throws SQLException;
}
