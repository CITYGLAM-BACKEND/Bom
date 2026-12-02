package com.city.glam.common.code;

import com.city.glam.common.message.OrbitScreen;

/**
 * Response messages every service may answer before any screen's own code runs (framework, security and database
 * errors), on the shared screen ORBIT/COMMON/COMMON/COMMON. Each has its own name and sentence; the API returns its
 * key, e.g. {@code orbit:common:common:common:unauthorized}. A screen's own messages live in the service
 * ({@code ApplicationCodes}, {@code AuthCodes} ...), on that screen.
 */
public final class OrbitCommonCodes {

    public static final OrbitResponseCode SUCCESS = OrbitResponseCode.success(OrbitScreen.COMMON, "success");
    public static final OrbitResponseCode CREATED = OrbitResponseCode.success(OrbitScreen.COMMON, "created");
    public static final OrbitResponseCode UPDATED = OrbitResponseCode.success(OrbitScreen.COMMON, "updated");
    public static final OrbitResponseCode DELETED = OrbitResponseCode.success(OrbitScreen.COMMON, "deleted");
    public static final OrbitResponseCode FETCHED = OrbitResponseCode.success(OrbitScreen.COMMON, "fetched");

    /** A constraint without its own code; message args: {0} field, {1} the validator's text. */
    public static final OrbitResponseCode FIELD_INVALID = OrbitResponseCode.field(OrbitScreen.COMMON, "field_invalid");
    /** The body is not readable JSON, or a value has the wrong type. */
    public static final OrbitResponseCode MALFORMED_REQUEST = OrbitResponseCode.field(OrbitScreen.COMMON, "malformed_request");

    /** The database refused the change (a unique or foreign key rule). */
    public static final OrbitResponseCode DATA_CONFLICT = OrbitResponseCode.rule(OrbitScreen.COMMON, "data_conflict");

    public static final OrbitResponseCode INTERNAL_ERROR = OrbitResponseCode.error(OrbitScreen.COMMON, "internal_error");
    public static final OrbitResponseCode SERVICE_UNAVAILABLE = OrbitResponseCode.error(OrbitScreen.COMMON, "service_unavailable");
    public static final OrbitResponseCode UNAUTHORIZED = OrbitResponseCode.error(OrbitScreen.COMMON, "unauthorized");
    public static final OrbitResponseCode ADMIN_LOGIN_REQUIRED = OrbitResponseCode.error(OrbitScreen.COMMON, "admin_login_required");
    public static final OrbitResponseCode FORBIDDEN = OrbitResponseCode.error(OrbitScreen.COMMON, "forbidden");
    public static final OrbitResponseCode ENDPOINT_NOT_FOUND = OrbitResponseCode.error(OrbitScreen.COMMON, "endpoint_not_found");
    public static final OrbitResponseCode METHOD_NOT_ALLOWED = OrbitResponseCode.error(OrbitScreen.COMMON, "method_not_allowed");
    public static final OrbitResponseCode UNSUPPORTED_MEDIA_TYPE = OrbitResponseCode.error(OrbitScreen.COMMON, "unsupported_media_type");
    /** Request body over the limit (the same message as the gateway's 413). */
    public static final OrbitResponseCode PAYLOAD_TOO_LARGE = OrbitResponseCode.error(OrbitScreen.COMMON, "payload_too_large");

    private OrbitCommonCodes() {
    }
}
