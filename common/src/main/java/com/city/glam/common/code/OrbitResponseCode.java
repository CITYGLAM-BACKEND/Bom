package com.city.glam.common.code;

import com.city.glam.common.dto.OrbitResponseStatus;
import com.city.glam.common.message.OrbitScreen;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * One response message: the screen it belongs to, its name and its status. The API returns its {@link #key()} in
 * {@code code}, the same key its texts have in Redis (without the {@code cityglam:messages:} prefix and the language):
 * <pre>
 * code   = orbit:settings:applications:application_list:application_in_use
 * Redis  = cityglam:messages:orbit:settings:applications:application_list:application_in_use:pt
 * status = 4 (a business rule)
 * </pre>
 * The status is kept here in Java (1 success, 2 technical / security error, 3 field validation, 4 business rule),
 * the sentences are rows of orbit_master_content_key / orbit_master_translation on that screen (content key code = the
 * name in upper case). Field checks name their code on the constraint as its key string, e.g.
 * {@code @Min(value = 0, message = "orbit:settings:applications:application_list:order_negative")}.
 *
 * @param screen application / module / page / component the message belongs to
 * @param name   the message's name (letters, digits and underscores, stored in lower case)
 * @param status the response status this message is answered with
 */
public record OrbitResponseCode(OrbitScreen screen, String name, OrbitResponseStatus status) {

    private static final Pattern NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_]*");
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_]+(:[A-Za-z0-9_]+){3}:[A-Za-z][A-Za-z0-9_]*");

    public OrbitResponseCode {
        if (screen == null || !screen.isComplete()) {
            throw new IllegalArgumentException("A response code needs a complete screen: " + screen);
        }
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("A response code needs a name of letters, digits and underscores: " + name);
        }
        if (status == null) {
            throw new IllegalArgumentException("A response code needs a status: " + name);
        }
        name = name.toLowerCase(Locale.ROOT);
    }

    /** {@code orbit:settings:applications:application_list:application_in_use}: what the API returns in {@code code}. */
    public String key() {
        return String.join(":", screen.application(), screen.module(), screen.page(), screen.component(), name)
                .toLowerCase(Locale.ROOT);
    }

    /** A request that worked (status 1). */
    public static OrbitResponseCode success(OrbitScreen screen, String name) {
        return new OrbitResponseCode(screen, name, OrbitResponseStatus.SUCCESS);
    }

    /** An invalid field or parameter (status 3). */
    public static OrbitResponseCode field(OrbitScreen screen, String name) {
        return new OrbitResponseCode(screen, name, OrbitResponseStatus.FIELD_VALIDATION_ERROR);
    }

    /** A business rule or permission the request breaks (status 4). */
    public static OrbitResponseCode rule(OrbitScreen screen, String name) {
        return new OrbitResponseCode(screen, name, OrbitResponseStatus.CENTER_VALIDATION_ERROR);
    }

    /** A technical or security error (status 2). */
    public static OrbitResponseCode error(OrbitScreen screen, String name) {
        return new OrbitResponseCode(screen, name, OrbitResponseStatus.ERROR);
    }

    /**
     * The field check a constraint names by its key string ({@code orbit:...:component:name}), or {@code null} when the
     * text is not such a key (a constraint without its own code).
     */
    public static OrbitResponseCode fieldKey(String key) {
        if (key == null || !KEY.matcher(key.trim()).matches()) {
            return null;
        }
        String[] parts = key.trim().split(":");
        return field(new OrbitScreen(parts[0], parts[1], parts[2], parts[3]), parts[4]);
    }

    @Override
    public String toString() {
        return key();
    }
}
