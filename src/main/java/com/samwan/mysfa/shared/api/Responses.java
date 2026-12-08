package com.samwan.mysfa.shared.api;

import com.samwan.mysfa.shared.domain.AggregateRoot;
import java.net.URI;
import java.util.function.Function;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Single-resource responses (ADR 0005): every one carries the resource's version as its ETag. */
public final class Responses {

    private Responses() {
    }

    public static <T extends AggregateRoot, R> ResponseEntity<R> ok(T item, Function<? super T, R> toBody) {
        return ResponseEntity.ok().eTag(ETags.of(item.version())).body(toBody.apply(item));
    }

    /** 201 with {@code Location} pointing at the new item under the current collection path. */
    public static <T extends AggregateRoot, R> ResponseEntity<R> created(T item, Function<? super T, R> toBody) {
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(item.getId()).toUri();
        return ResponseEntity.created(location).eTag(ETags.of(item.version())).body(toBody.apply(item));
    }
}
