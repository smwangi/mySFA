package com.samwan.mysfa.shared.persistence;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** Cursor-paginated reads (ADR 0005) and small specification helpers for application services. */
public final class Pages {

    private Pages() {
    }

    /** Up to {@code limit} items in id (creation) order whose id is greater than {@code after}. */
    public static <T> List<T> after(JpaSpecificationExecutor<T> repository, Specification<T> filter, UUID after, int limit) {
        Specification<T> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (after != null) {
                predicates.add(cb.greaterThan(root.<UUID>get("id"), after));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        if (filter != null) {
            spec = spec.and(filter);
        }
        return repository.findBy(spec, query -> query.sortBy(Sort.by("id")).limit(limit).all());
    }

    /** {@code attribute = value}, or no restriction when the value is null. */
    public static <T> Specification<T> equal(String attribute, Object value) {
        return value == null ? null : (root, query, cb) -> cb.equal(root.get(attribute), value);
    }

    /** All non-null specifications combined; null when there are none. */
    @SafeVarargs
    public static <T> Specification<T> allOf(Specification<T>... specs) {
        Specification<T> result = null;
        for (Specification<T> spec : specs) {
            if (spec != null) {
                result = result == null ? spec : result.and(spec);
            }
        }
        return result;
    }

    /** Case-insensitive "contains", with LIKE wildcards in {@code text} taken literally; null for no restriction. */
    public static <T> Specification<T> containsIgnoringCase(String attribute, String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String pattern = "%" + text.strip().toLowerCase(java.util.Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get(attribute)), pattern, '\\');
    }
}
