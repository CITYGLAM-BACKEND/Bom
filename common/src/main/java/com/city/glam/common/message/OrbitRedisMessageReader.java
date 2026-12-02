package com.city.glam.common.message;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Reads texts from Redis, where Master-Data-Service keeps them ({@link OrbitMessageKeys}): one {@code MGET} of
 * {@code <text key>:<language>} for the client's languages and the default language, on the request's screen, then on
 * COMMON when that screen has no text for the code.
 * <ul>
 *   <li>Every text found is kept in memory for {@code cityglam.messages.cache-ttl} (default 1 minute), so Redis is
 *       NOT on the path of every API response; an edit published by Master-Data is visible within that time.</li>
 *   <li>When Redis cannot be reached, the last copy is used even if older; without one the message is the code itself
 *       (the request never fails because of a message).</li>
 *   <li>Only texts that exist are remembered, and at most {@value #MAX_ENTRIES} of them: the screen comes from client
 *       headers, so made-up screens must not fill the memory.</li>
 *   <li>The response status (1-4) is not stored: the response builder derives it from the HTTP status.</li>
 * </ul>
 */
public class OrbitRedisMessageReader implements OrbitMessageReader {

    private static final Logger log = LoggerFactory.getLogger(OrbitRedisMessageReader.class);
    private static final long WARN_EVERY_MILLIS = 60_000;
    static final int MAX_ENTRIES = 10_000;

    private record Cached(String value, long expiresAt) {
    }

    private final Function<List<String>, List<String>> values;
    private final String prefix;
    private final long ttlMillis;
    private final LongSupplier clock;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();
    private volatile long lastWarning;

    public OrbitRedisMessageReader(StringRedisTemplate redis, String prefix, Duration cacheTtl) {
        this(keys -> redis.opsForValue().multiGet(keys), prefix, cacheTtl, System::currentTimeMillis);
    }

    /** Without the in-memory copy (every lookup goes to Redis). */
    public OrbitRedisMessageReader(StringRedisTemplate redis, String prefix) {
        this(redis, prefix, Duration.ZERO);
    }

    /** For tests: any keys -> values lookup (null for a missing key), no in-memory copy. */
    public OrbitRedisMessageReader(Function<List<String>, List<String>> values, String prefix) {
        this(values, prefix, Duration.ZERO, System::currentTimeMillis);
    }

    /** For tests: any keys -> values lookup, with an in-memory copy and a clock. */
    public OrbitRedisMessageReader(Function<List<String>, List<String>> values, String prefix, Duration cacheTtl, LongSupplier clock) {
        this.values = values;
        this.prefix = prefix;
        this.ttlMillis = cacheTtl == null ? 0 : cacheTtl.toMillis();
        this.clock = clock;
    }

    @Override
    public OrbitResolvedMessage resolve(String code, OrbitScreen screen, Locale locale, Object... args) {
        List<OrbitScreen> candidates = screen == null || screen.equals(OrbitScreen.COMMON) ? List.of(OrbitScreen.COMMON) : List.of(screen, OrbitScreen.COMMON);
        try {
            String defaultLanguage = lookup(List.of(OrbitMessageKeys.defaultLanguage(prefix))).getFirst();
            List<String> languages = OrbitMessageTexts.languages(locale, defaultLanguage);
            for (OrbitScreen candidate : candidates) {
                List<String> keys = languages.stream().map(language -> OrbitMessageKeys.text(prefix, candidate, code, language)).toList();
                List<String> texts = lookup(keys);
                for (int i = 0; i < keys.size(); i++) {
                    String text = texts.get(i);
                    if (text != null && !text.isBlank()) {
                        return new OrbitResolvedMessage(OrbitMessageTexts.fill(text, args), null, candidate.path() + " " + languages.get(i));
                    }
                }
            }
            return new OrbitResolvedMessage(code, null, "no message key");
        } catch (RuntimeException e) {
            long now = System.currentTimeMillis();
            if (now - lastWarning > WARN_EVERY_MILLIS) {
                lastWarning = now;
                log.warn("Response messages: Redis unavailable, answering with codes only: {}", e.getMessage());
            }
            return new OrbitResolvedMessage(code, null, "redis unavailable");
        }
    }

    /** The values of these keys (null where missing), from the in-memory copy when fresh, else in one MGET. */
    private List<String> lookup(List<String> keys) {
        if (keys.isEmpty()) {
            return List.of();
        }
        if (ttlMillis <= 0) {
            return orNulls(values.apply(keys), keys.size());
        }
        long now = clock.getAsLong();
        List<String> result = new ArrayList<>(keys.size());
        List<String> missing = new ArrayList<>();
        for (String key : keys) {
            Cached cached = cache.get(key);
            result.add(cached != null && cached.expiresAt() > now ? cached.value() : null);
            if (cached == null || cached.expiresAt() <= now) {
                missing.add(key);
            }
        }
        if (missing.isEmpty()) {
            return result;
        }
        List<String> fresh;
        try {
            fresh = orNulls(values.apply(missing), missing.size());
        } catch (RuntimeException e) {
            // Redis down: older copies beat bare codes
            boolean any = false;
            for (int i = 0; i < keys.size(); i++) {
                Cached cached = cache.get(keys.get(i));
                if (cached != null) {
                    result.set(i, cached.value());
                    any = true;
                }
            }
            if (any) {
                return result;
            }
            throw e;
        }
        for (int m = 0; m < missing.size(); m++) {
            String key = missing.get(m);
            String value = fresh.get(m);
            if (value != null && !value.isBlank()) {
                if (cache.size() >= MAX_ENTRIES) {
                    cache.clear();
                }
                cache.put(key, new Cached(value, now + ttlMillis));
            } else {
                cache.remove(key);
            }
            result.set(keys.indexOf(key), value);
        }
        return result;
    }

    private static List<String> orNulls(List<String> values, int size) {
        if (values != null && values.size() == size) {
            return values;
        }
        List<String> none = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            none.add(null);
        }
        return none;
    }
}
