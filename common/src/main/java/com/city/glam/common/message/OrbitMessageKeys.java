package com.city.glam.common.message;

import java.util.Locale;

/**
 * Layout of the texts in Redis database 2 ({@code RedisStores.messages()}). Master-Data-Service writes it; every
 * service reads it. One plain string per text and language, holding only the text; every part of the key is lower case.
 *
 * <pre>
 * cityglam:messages:orbit:settings:applications:application_list:title:en   = Applications
 * cityglam:messages:orbit:settings:applications:application_list:title:pt   = Aplicações
 * cityglam:messages:orbit:master_data:continent:continent_form:continent_already_exists:pt     = Já existe um continente com o código {0}
 * cityglam:messages:default-language                                        = en   (the fallback language)
 * cityglam:messages:index                                                   = set of every text key above
 * </pre>
 * Look a text up with {@code redis-cli -n 2 GET "cityglam:messages:orbit:common:common:common:unauthorized:en"}.
 */
public final class OrbitMessageKeys {

    public static final String DEFAULT_PREFIX = "cityglam:messages:";

    private OrbitMessageKeys() {
    }

    /**
     * {@code cityglam:messages:orbit:settings:applications:application_list:title}: application, module, page,
     * component and code, all in lower case, separated by colons (MASTER_DATA stays master_data, TITLE becomes title)
     * - the same key the Content Keys screen shows. The texts are under this key plus {@code :<language>}.
     */
    public static String key(String prefix, OrbitScreen screen, String code) {
        return prefix + String.join(":", screen.application(), screen.module(), screen.page(), screen.component(), code.trim())
                .toLowerCase(Locale.ROOT);
    }

    /** {@code cityglam:messages:orbit:settings:applications:application_list:title:pt}: the text in one language. */
    public static String text(String prefix, OrbitScreen screen, String code, String language) {
        return key(prefix, screen, code) + ":" + language.trim().toLowerCase(Locale.ROOT);
    }

    /** The default language (fallback when the client's language has no text). */
    public static String defaultLanguage(String prefix) {
        return prefix + "default-language";
    }

    /** Set holding every text key, so keys of deleted rows can be removed. */
    public static String index(String prefix) {
        return prefix + "index";
    }
}
