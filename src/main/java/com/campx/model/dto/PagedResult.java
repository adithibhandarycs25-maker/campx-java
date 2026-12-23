package com.campx.model.dto;

import java.util.List;

/**
 * Generic container for paginated API query results.
 *
 * @param <T> item view type
 */
public record PagedResult<T>(List<T> items, int total) {
}
