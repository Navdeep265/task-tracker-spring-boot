package com.example.tasktracker;

import java.util.Set;
import org.springframework.data.domain.*;

final class Pagination {
    private Pagination() {}
    static Pageable of(int page, int size, String field, String direction, Set<String> allowed) {
        if (page < 0 || size < 1 || size > 100) throw ApiException.bad("page must be non-negative and size must be 1-100");
        if (!allowed.contains(field)) throw ApiException.bad("Unsupported sort field");
        if (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction)) throw ApiException.bad("direction must be asc or desc");
        return PageRequest.of(page, size, Sort.by(Sort.Direction.fromString(direction), field).and(Sort.by("id")));
    }
}
