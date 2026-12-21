package com.librarymanagement.common.response;

import java.util.List;

public record PaginatedResponse<T>(
        List<T> items,
        long page,
        long pageSize,
        long totalElements,
        long totalPages
) {
}
