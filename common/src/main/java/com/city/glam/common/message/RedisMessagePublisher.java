package com.city.glam.common.message;

import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Writes the texts to Redis database 2 ({@link MessageKeys}, {@code RedisStores.messages()}): one plain string per
 * text and language, holding only the text. Used only by Master-Data-Service, which owns the text tables. New values
 * are written first and keys of rows that no longer exist are deleted after, so readers never see a gap while a publish
 * runs.
 */
public class RedisMessagePublisher {

    private final StringRedisTemplate redis;
    private final String prefix;

    public RedisMessagePublisher(StringRedisTemplate redis, String prefix) {
        this.redis = redis;
        this.prefix = prefix;
    }

    /**
     * One pipelined round trip writes every text, then the keys that are gone are deleted (a few thousand texts are
     * published in milliseconds by every Master-Data replica).
     *
     * @return the number of text keys now in Redis
     */
    public int publish(Collection<MessageRow> rows, String defaultLanguage) {
        Map<String, String> texts = toTexts(rows, defaultLanguage);
        String language = defaultLanguage == null || defaultLanguage.isBlank() ? null : defaultLanguage.trim().toLowerCase(Locale.ROOT);
        redis.executePipelined((RedisCallback<Object>) connection -> {
            texts.forEach((key, value) -> connection.stringCommands().set(bytes(key), bytes(value)));
            if (language != null) {
                connection.stringCommands().set(bytes(MessageKeys.defaultLanguage(prefix)), bytes(language));
            }
            return null;
        });
        String index = MessageKeys.index(prefix);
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

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Key -> text: one entry per screen, code and language that has a text. A text without a translation in the
     * default language gets its default value (English) there, so the fallback language always has it.
     */
    public Map<String, String> toTexts(Collection<MessageRow> rows, String defaultLanguage) {
        Map<String, String> texts = new LinkedHashMap<>();
        Map<String, String> defaults = new LinkedHashMap<>();
        for (MessageRow row : rows) {
            Screen screen = new Screen(row.application(), row.module(), row.page(), row.component());
            if (!screen.isComplete() || row.code() == null || row.code().isBlank()) {
                continue;
            }
            if (row.language() != null && row.text() != null && !row.text().isBlank()) {
                texts.put(MessageKeys.text(prefix, screen, row.code(), row.language()), row.text());
            }
            if (row.defaultValue() != null && !row.defaultValue().isBlank() && defaultLanguage != null && !defaultLanguage.isBlank()) {
                defaults.putIfAbsent(MessageKeys.text(prefix, screen, row.code(), defaultLanguage), row.defaultValue());
            }
        }
        defaults.forEach(texts::putIfAbsent);
        return texts;
    }
}
