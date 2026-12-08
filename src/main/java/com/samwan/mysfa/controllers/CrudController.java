package com.samwan.mysfa.controllers;

import com.samwan.mysfa.model.EntityIds;
import com.samwan.mysfa.services.BaseService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * List / get / create / replace endpoints for one entity type. Subclasses only supply the path
 * ({@code @RequestMapping}) and the service.
 *
 * <ul>
 *   <li>{@code GET    /}              all rows; {@code ?active=true|false} filters on {@code isactive}</li>
 *   <li>{@code GET    /{id}}          one row, or 404</li>
 *   <li>{@code POST   /}              insert (the database assigns the id), 201 with Location</li>
 *   <li>{@code PUT    /{id}}          replace an existing row, or 404</li>
 *   <li>{@code DELETE /{id}}          soft delete, 204; 404 if missing or already deleted</li>
 * </ul>
 */
public abstract class CrudController<T> extends BaseController {

    private final BaseService<T> service;

    protected CrudController(BaseService<T> service) {
        this.service = service;
    }

    @GetMapping
    public List<T> list(@RequestParam(required = false) Boolean active) {
        return service.fetchAll(active);
    }

    @GetMapping("/{id}")
    public T get(@PathVariable Long id) {
        T entity = service.fetchOne(id);
        if (entity == null) {
            throw notFound(id);
        }
        return entity;
    }

    @PostMapping
    public ResponseEntity<T> create(@Valid @RequestBody T entity) {
        T created = service.create(entity);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(EntityIds.get(created))
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public T replace(@PathVariable Long id, @Valid @RequestBody T entity) {
        return service.replace(id, entity).orElseThrow(() -> notFound(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        if (!service.delete(id)) {
            throw notFound(id);
        }
    }

    private static ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No record with id " + id);
    }
}
