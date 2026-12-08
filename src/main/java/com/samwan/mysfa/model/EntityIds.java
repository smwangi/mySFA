package com.samwan.mysfa.model;

import jakarta.persistence.Id;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.util.ReflectionUtils;

/**
 * Reads and writes an entity's {@code @Id} field. The entities name their id differently
 * ({@code modeId}, {@code regionId}, ...), so generic code goes through this helper.
 */
public final class EntityIds {

    private static final Map<Class<?>, Field> ID_FIELDS = new ConcurrentHashMap<>();

    private EntityIds() {
    }

    public static Object get(Object entity) {
        return ReflectionUtils.getField(idField(entity.getClass()), entity);
    }

    public static void set(Object entity, Object id) {
        ReflectionUtils.setField(idField(entity.getClass()), entity, id);
    }

    private static Field idField(Class<?> type) {
        return ID_FIELDS.computeIfAbsent(type, t -> {
            for (Class<?> c = t; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (f.isAnnotationPresent(Id.class)) {
                        ReflectionUtils.makeAccessible(f);
                        return f;
                    }
                }
            }
            throw new IllegalArgumentException(t.getName() + " has no @Id field");
        });
    }
}
