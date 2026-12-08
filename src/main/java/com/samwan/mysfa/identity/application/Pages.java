package com.samwan.mysfa.identity.application;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** Cursor-paginated reads (ADR 0005): items in id order after an optional id. */
final class Pages {

    private Pages() {
    }

    static <T> List<T> after(JpaSpecificationExecutor<T> repository, Specification<T> filter, UUID after, int limit) {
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

    static <T> Specification<T> equal(String attribute, Object value) {
        return value == null ? null : (root, query, cb) -> cb.equal(root.get(attribute), value);
    }

    @SafeVarargs
    static <T> Specification<T> allOf(Specification<T>... specs) {
        Specification<T> result = null;
        for (Specification<T> spec : specs) {
            if (spec != null) {
                result = result == null ? spec : result.and(spec);
            }
        }
        return result;
    }
}
