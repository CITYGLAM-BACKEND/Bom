package com.city.glam.common.message;

import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Writes the texts to Redis database 2 ({@link OrbitMessageKeys}, {@code RedisStores.messages()}): one plain string per
 * text and language, holding only the text. Used only by Master-Data-Service, which owns the text tables. New values
 * are written first and keys of rows that no longer exist are deleted after, so readers never see a gap while a publish
 * runs.
 */
public class OrbitRedisMessagePublisher {

    private final StringRedisTemplate redis;
    private final String prefix;

    public OrbitRedisMessagePublisher(StringRedisTemplate redis, String prefix) {
        this.redis = redis;
        this.prefix = prefix;
    }

    /**
     * Texts written per pipelined round trip. Every Redis command has the shared client time-out (REDIS_TIMEOUT, 1s by
     * default): one pipeline with all ~3,000 texts could not finish inside it on a busy machine ("SET. Command timed out
     * after 1 second(s)"), so the texts go in batches that each finish in a few milliseconds.
     */
    static final int BATCH_SIZE = 500;

    /**
     * Writes every text in pipelined batches of {@link #BATCH_SIZE}, then the default language, then deletes the keys
     * that are gone (a few thousand texts are published in well under a second by every Master-Data replica).
     *
     * @return the number of text keys now in Redis
     */
    public int publish(Collection<OrbitMessageRow> rows, String defaultLanguage) {
        Map<String, String> texts = toTexts(rows, defaultLanguage);
        String language = defaultLanguage == null || defaultLanguage.isBlank() ? null : defaultLanguage.trim().toLowerCase(Locale.ROOT);
        for (List<Map.Entry<String, String>> batch : batches(texts, BATCH_SIZE)) {
            redis.executePipelined((RedisCallback<Object>) connection -> {
                batch.forEach(text -> connection.stringCommands().set(bytes(text.getKey()), bytes(text.getValue())));
                return null;
            });
        }
        if (language != null) {
            redis.opsForValue().set(OrbitMessageKeys.defaultLanguage(prefix), language);
        }
        String index = OrbitMessageKeys.index(prefix);
        Set<String> previous = redis.opsForSet().members(index);
        if (previous != null) {
            Set<String> removed = new HashSet<>(previous);
            removed.removeAll(texts.keySet());
            if (!removed.isEmpty()) {
                redis.delete(removed);
                redis.opsForSet().remove(index, removed.toArray());
            }
        }
        if (!texts.isEmpty()) {
            redis.opsForSet().add(index, texts.keySet().toArray(String[]::new));
        }
        return texts.size();
    }

    /** The entries in order, split into lists of at most {@code size} (the last one may be shorter). */
    static <K, V> List<List<Map.Entry<K, V>>> batches(Map<K, V> map, int size) {
        List<List<Map.Entry<K, V>>> batches = new ArrayList<>();
        List<Map.Entry<K, V>> batch = new ArrayList<>(size);
        for (Map.Entry<K, V> entry : map.entrySet()) {
            batch.add(entry);
            if (batch.size() == size) {
                batches.add(batch);
                batch = new ArrayList<>(size);
            }
        }
        if (!batch.isEmpty()) {
            batches.add(batch);
        }
        return batches;
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Key -> text: one entry per screen, code and language that has a text. A text without a translation in the
     * default language gets its default value (English) there, so the fallback language always has it.
     */
    public Map<String, String> toTexts(Collection<OrbitMessageRow> rows, String defaultLanguage) {
        Map<String, String> texts = new LinkedHashMap<>();
        Map<String, String> defaults = new LinkedHashMap<>();
        for (OrbitMessageRow row : rows) {
            OrbitScreen screen = new OrbitScreen(row.application(), row.module(), row.page(), row.component());
            if (!screen.isComplete() || row.code() == null || row.code().isBlank()) {
                continue;
            }
            if (row.language() != null && row.text() != null && !row.text().isBlank()) {
                texts.put(OrbitMessageKeys.text(prefix, screen, row.code(), row.language()), row.text());
            }
            if (row.defaultValue() != null && !row.defaultValue().isBlank() && defaultLanguage != null && !defaultLanguage.isBlank()) {
                defaults.putIfAbsent(OrbitMessageKeys.text(prefix, screen, row.code(), defaultLanguage), row.defaultValue());
            }
        }
        defaults.forEach(texts::putIfAbsent);
        return texts;
    }
}
