package com.samwan.mysfa.reference.application;

import com.samwan.mysfa.reference.domain.ReferenceItem;
import com.samwan.mysfa.reference.domain.ReferenceItemRepository;
import com.samwan.mysfa.shared.domain.AlreadyExistsException;
import com.samwan.mysfa.shared.domain.NotFoundException;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases for one reference list. One instance per list, wired in {@link ReferenceDataServices}.
 *
 * <p>{@link #update} and {@link #delete} take a callback that runs inside the transaction on the
 * loaded item, so a caller's precondition check (the HTTP {@code If-Match}) and the change see
 * the same version. A concurrent change after that still fails at commit through optimistic
 * locking.
 */
@Transactional
public class ReferenceItemService<T extends ReferenceItem> {

    private final ReferenceItemRepository<T> repository;
    private final String label;

    /** @param label what one item is called in messages, e.g. "Industry" */
    public ReferenceItemService(ReferenceItemRepository<T> repository, String label) {
        this.repository = repository;
        this.label = label;
    }

    /**
     * Items in id (creation) order.
     *
     * @param active only active (true) or retired (false) items; null for both
     * @param after  exclusive id to continue after, or null for the first page
     * @param limit  at most this many items
     */
    @Transactional(readOnly = true)
    public List<T> list(Boolean active, UUID after, int limit) {
        return list(null, active, after, limit);
    }

    protected List<T> list(Specification<T> filter, Boolean active, UUID after, int limit) {
        Specification<T> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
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

    /** @throws NotFoundException if there is no such item or it was deleted */
    @Transactional(readOnly = true)
    public T get(UUID id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException(label, id));
    }

    /** @throws AlreadyExistsException if the list already has an item with the same code */
    public T create(T item) {
        if (repository.exists(sameCode(item))) {
            throw new AlreadyExistsException(label + " with code " + item.code() + " already exists.");
        }
        return repository.save(item);
    }

    /** Loads the item, applies {@code change} and returns it with its new version. */
    public T update(UUID id, Consumer<? super T> change) {
        T item = get(id);
        change.accept(item);
        return item;
    }

    /** Soft-deletes the item after {@code precondition} accepted it. */
    public void delete(UUID id, Consumer<? super T> precondition) {
        T item = get(id);
        precondition.accept(item);
        repository.delete(item);
    }

    /** Items that would clash with {@code item}'s code; lists with a narrower scope override this. */
    protected Specification<T> sameCode(T item) {
        return (root, query, cb) -> cb.equal(root.get("code"), item.code());
    }
}
