package com.city.glam.common.message;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * The language order of a lookup and the filling of {0}, {1} ...: the client's language (e.g. {@code pt-BR}, then
 * {@code pt}), else the default language; each one is a key {@code <text key>:<language>} ({@link OrbitMessageKeys}).
 */
public final class OrbitMessageTexts {

    private OrbitMessageTexts() {
    }

    /** Replaces {0}, {1} ... without MessageFormat, so texts may contain apostrophes and braces freely. */
    public static String fill(String text, Object... args) {
        if (args == null || args.length == 0) {
            return text;
        }
        String result = text;
        for (int i = 0; i < args.length; i++) {
            result = result.replace("{" + i + "}", String.valueOf(args[i]));
        }
        return result;
    }

    /** Languages to try, in order: regional, language, default language (lower case, no duplicates). */
    public static List<String> languages(Locale locale, String defaultLanguage) {
        LinkedHashSet<String> order = new LinkedHashSet<>();
        if (locale != null && !locale.getLanguage().isEmpty()) {
            order.add(locale.toLanguageTag().toLowerCase(Locale.ROOT));
            order.add(locale.getLanguage().toLowerCase(Locale.ROOT));
        }
        if (defaultLanguage != null && !defaultLanguage.isBlank()) {
            order.add(defaultLanguage.trim().toLowerCase(Locale.ROOT));
        }
        return List.copyOf(order);
    }
}
