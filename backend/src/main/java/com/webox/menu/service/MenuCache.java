package com.webox.menu.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class MenuCache {
    private final Map<String, Entry> store = new ConcurrentHashMap<>();
    private final long ttlSeconds;
    private final Clock clock;

    public MenuCache(@Value("${webox.menu-cache-seconds:60}") long ttlSeconds, Clock clock) {
        this.ttlSeconds = ttlSeconds;
        this.clock = clock;
    }

    public <T> T get(String key, Class<T> type) {
        Entry entry = store.get(key);
        if (entry == null) {
            return null;
        }
        if (entry.expiresAt.isBefore(clock.instant())) {
            store.remove(key);
            return null;
        }
        return type.cast(entry.value);
    }

    public void put(String key, Object value) {
        store.put(key, new Entry(value, clock.instant().plusSeconds(ttlSeconds)));
    }

    public void evict(String key) {
        store.remove(key);
    }

    public void evictAll() {
        store.clear();
    }

    public List<String> keys() {
        return List.copyOf(store.keySet());
    }

    private record Entry(Object value, Instant expiresAt) {
    }
}
