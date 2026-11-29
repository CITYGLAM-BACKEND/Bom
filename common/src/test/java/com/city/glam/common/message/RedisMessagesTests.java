package com.city.glam.common.message;

import com.city.glam.common.code.ResponseCode;
import com.city.glam.common.dto.ResponseStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/** Publisher hash layout + reader lookup, with a map standing in for Redis. */
class RedisMessagesTests {

    private static final String P = MessageKeys.DEFAULT_PREFIX;
    private static final Screen FORM = new Screen("ORBIT", "MASTER_DATA", "CONTINENT", "CONTINENT_FORM");
    private static final Locale PT = Locale.forLanguageTag("pt");

    private static MessageRow row(Screen s, String code, String type, String def, String lang, String text) {
        return new MessageRow(s.application(), s.module(), s.page(), s.component(), code, type, def, lang, text);
    }

    private static final List<MessageRow> ROWS = List.of(
            row(Screen.COMMON, "unauthorized", "ERROR", "Authentication required", "en", "Authentication required"),
            row(Screen.COMMON, "unauthorized", "ERROR", "Authentication required", "pt", "Autenticação necessária"),
            row(Screen.COMMON, "created", "SUCCESS", "Record created", "en", "Record created"),
            row(FORM, "created", "SUCCESS", "Continent created", "pt", "Continente criado"),
            row(FORM, "continent_already_exists", "WARNING", "A continent with code {0} already exists", "en", "A continent with code {0} already exists"),
            row(FORM, "continent_already_exists", "WARNING", "A continent with code {0} already exists", "pt", "Já existe um continente com o código {0}"),
            row(FORM, "language_not_available", "WARNING", "Language {0} is not available", null, null),
            row(FORM, "code_invalid", "VALIDATION", null, null, null));

    /** What Redis would hold after a publish: one plain string per text and language, plus the default language. */
    private static final Map<String, String> REDIS = redis(new RedisMessagePublisher(null, P).toTexts(ROWS, "en"));

    private static Map<String, String> redis(Map<String, String> texts) {
        Map<String, String> redis = new HashMap<>(texts);
        redis.put(MessageKeys.defaultLanguage(P), "en");
        return redis;
    }

    /** MGET over a map: the value of each key, null where missing. */
    private static List<String> mget(Map<String, String> redis, List<String> keys) {
        return keys.stream().map(redis::get).toList();
    }

    private static final MessageReader READER = new RedisMessageReader(keys -> mget(REDIS, keys), P);

    @Test
    void publisherWritesOneStringPerTextAndLanguage() {
        assertThat(REDIS).containsEntry("cityglam:messages:orbit:master_data:continent:continent_form:continent_already_exists:en",
                "A continent with code {0} already exists");
        assertThat(REDIS).containsEntry("cityglam:messages:orbit:master_data:continent:continent_form:continent_already_exists:pt",
                "Já existe um continente com o código {0}");
        // 20002 has no translation: its English default is kept under the default language
        assertThat(REDIS).containsEntry("cityglam:messages:orbit:master_data:continent:continent_form:language_not_available:en", "Language {0} is not available");
        // code_invalid has neither: no key
        assertThat(REDIS.keySet()).noneMatch(k -> k.contains(":code_invalid"));
        assertThat(REDIS).hasSize(9); // 8 texts + default language
    }

    @Test
    void keysAreAllLowerCaseCodesIncluded() {
        Screen list = new Screen("ORBIT", "SETTINGS", "APPLICATIONS", "APPLICATION_LIST");
        assertThat(MessageKeys.key(P, list, "ENTER_NAMES")).isEqualTo("cityglam:messages:orbit:settings:applications:application_list:enter_names");
        Map<String, String> texts = new RedisMessagePublisher(null, P)
                .toTexts(List.of(row(list, "TITLE", "TITLE", "Applications", "pt", "Aplicações")), "en");
        assertThat(texts).containsOnly(
                Map.entry("cityglam:messages:orbit:settings:applications:application_list:title:pt", "Aplicações"),
                Map.entry("cityglam:messages:orbit:settings:applications:application_list:title:en", "Applications"));
        // A reader asking with the stored code (upper case) finds the same text
        Map<String, String> redis = redis(texts);
        assertThat(new RedisMessageReader(keys -> mget(redis, keys), P).resolve("TITLE", list, PT).text()).isEqualTo("Aplicações");
    }

    @Test
    void screenTextInTheClientsLanguageWithArguments() {
        ResolvedMessage m = READER.resolve("continent_already_exists", FORM, PT, "AFRICA");
        assertThat(m.text()).isEqualTo("Já existe um continente com o código AFRICA");
        // The status is not stored: the response builder derives it from the HTTP status
        assertThat(m.status()).isNull();
    }

    @Test
    void regionalLanguageThenLanguageThenDefaultLanguage() {
        assertThat(READER.resolve("continent_already_exists", FORM, Locale.forLanguageTag("pt-BR"), "EU").text()).isEqualTo("Já existe um continente com o código EU");
        assertThat(READER.resolve("continent_already_exists", FORM, Locale.FRENCH, "EU").text()).isEqualTo("A continent with code EU already exists");
        assertThat(READER.resolve("continent_already_exists", FORM, null, "EU").text()).isEqualTo("A continent with code EU already exists");
    }

    @Test
    void codeMissingOnTheScreenComesFromCommonAndNoScreenMeansCommon() {
        assertThat(READER.resolve("unauthorized", FORM, PT).text()).isEqualTo("Autenticação necessária");
        assertThat(READER.resolve("created", FORM, PT).text()).isEqualTo("Continente criado");
        assertThat(READER.resolve("created", null, PT).text()).isEqualTo("Record created");
    }

    @Test
    void defaultValueThenTheCodeItself() {
        assertThat(READER.resolve("language_not_available", FORM, PT, "xx").text()).isEqualTo("Language xx is not available");
        assertThat(READER.resolve("code_invalid", FORM, PT).text()).isEqualTo("code_invalid");
        ResolvedMessage unknown = READER.resolve("no_such_message", FORM, PT);
        assertThat(unknown.text()).isEqualTo("no_such_message");
        assertThat(unknown.status()).isNull();
    }

    @Test
    void redisDownMeansCodesOnly() {
        MessageReader down = new RedisMessageReader(keys -> {
            throw new IllegalStateException("Connection refused");
        }, P);
        ResolvedMessage m = down.resolve("unauthorized", FORM, PT);
        assertThat(m.text()).isEqualTo("unauthorized");
        assertThat(m.status()).isNull();
    }

    @Test
    void screenHeadersMustAllBePresentAndAreCaseInsensitive() {
        assertThat(Screen.fromHeaders(h -> switch (h) {
            case Screen.HEADER_APPLICATION -> "orbit";
            case Screen.HEADER_MODULE -> "master_data";
            case Screen.HEADER_PAGE -> "continent";
            case Screen.HEADER_COMPONENT -> " continent_form ";
            default -> null;
        })).isEqualTo(FORM);
        assertThat(Screen.fromHeaders(h -> h.equals(Screen.HEADER_COMPONENT) ? null : "X")).isNull();
    }

    @Test
    void textsWithApostrophesAndBracesStayIntact() {
        assertThat(MessageTexts.fill("You don't have {0} {braces}", "x")).isEqualTo("You don't have x {braces}");
    }

    @Test
    void statusIsDerivedFromHttpWhenRedisHasNone() {
        assertThat(ResponseStatus.derive(201, false)).isEqualTo(ResponseStatus.SUCCESS);
        assertThat(ResponseStatus.derive(400, true)).isEqualTo(ResponseStatus.FIELD_VALIDATION_ERROR);
        assertThat(ResponseStatus.derive(409, false)).isEqualTo(ResponseStatus.CENTER_VALIDATION_ERROR);
        assertThat(ResponseStatus.derive(401, false)).isEqualTo(ResponseStatus.ERROR);
    }

    @Test
    void aCodeIsItsScreenAndNameAndKeepsItsStatus() {
        Screen applications = new Screen("ORBIT", "SETTINGS", "APPLICATIONS", "APPLICATION_LIST");
        ResponseCode inUse = ResponseCode.rule(applications, "APPLICATION_IN_USE");
        assertThat(inUse.key()).isEqualTo("orbit:settings:applications:application_list:application_in_use");
        assertThat(inUse.status()).isEqualTo(ResponseStatus.CENTER_VALIDATION_ERROR);
        assertThat(ResponseCode.success(applications, "application_saved").status()).isEqualTo(ResponseStatus.SUCCESS);
        assertThat(ResponseCode.error(Screen.COMMON, "internal_error").key()).isEqualTo("orbit:common:common:common:internal_error");

        ResponseCode field = ResponseCode.fieldKey("orbit:settings:applications:application_list:order_negative");
        assertThat(field.key()).isEqualTo("orbit:settings:applications:application_list:order_negative");
        assertThat(field.status()).isEqualTo(ResponseStatus.FIELD_VALIDATION_ERROR);
        assertThat(ResponseCode.fieldKey("must not be blank")).isNull();
        assertThat(ResponseCode.fieldKey("10302")).isNull();
    }

    @Test
    void readsRedisOncePerCacheTtlAndUsesTheLastCopyWhenRedisIsDown() {
        AtomicInteger lookups = new AtomicInteger();
        AtomicBoolean redisDown = new AtomicBoolean();
        AtomicLong now = new AtomicLong(1_000);
        MessageReader cached = new RedisMessageReader(keys -> {
            lookups.incrementAndGet();
            if (redisDown.get()) {
                throw new IllegalStateException("connection refused");
            }
            return mget(REDIS, keys);
        }, P, Duration.ofSeconds(60), now::get);

        String first = cached.resolve("continent_already_exists", FORM, PT, "AFRICA").text();
        int afterFirst = lookups.get();
        assertThat(cached.resolve("continent_already_exists", FORM, PT, "AFRICA").text()).isEqualTo(first);
        assertThat(lookups.get()).as("served from memory").isEqualTo(afterFirst);

        now.addAndGet(61_000);
        redisDown.set(true);
        assertThat(cached.resolve("continent_already_exists", FORM, PT, "AFRICA").text()).as("older copy while Redis is down").isEqualTo(first);
        assertThat(lookups.get()).isGreaterThan(afterFirst);
    }

    @Test
    void madeUpScreensAreNeverRemembered() {
        AtomicInteger lookups = new AtomicInteger();
        MessageReader cached = new RedisMessageReader(keys -> {
            lookups.incrementAndGet();
            return keys.stream().map(k -> (String) null).toList();
        }, P, Duration.ofSeconds(60), System::currentTimeMillis);
        Screen invented = new Screen("X", "Y", "Z", "W");
        cached.resolve("continent_already_exists", invented, PT);
        cached.resolve("continent_already_exists", invented, PT);
        // Nothing found = nothing kept: every call asks Redis again (default language, the screen, COMMON)
        assertThat(lookups.get()).isEqualTo(6);
    }
}
