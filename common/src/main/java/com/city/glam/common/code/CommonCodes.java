package com.city.glam.common.code;

import com.city.glam.common.message.Screen;

/**
 * Response messages every service may answer before any screen's own code runs (framework, security and database
 * errors), on the shared screen ORBIT/COMMON/COMMON/COMMON. Each has its own name and sentence; the API returns its
 * key, e.g. {@code orbit:common:common:common:unauthorized}. A screen's own messages live in the service
 * ({@code ApplicationCodes}, {@code AuthCodes} ...), on that screen.
 */
public final class CommonCodes {

    public static final ResponseCode SUCCESS = ResponseCode.success(Screen.COMMON, "success");
    public static final ResponseCode CREATED = ResponseCode.success(Screen.COMMON, "created");
    public static final ResponseCode UPDATED = ResponseCode.success(Screen.COMMON, "updated");
    public static final ResponseCode DELETED = ResponseCode.success(Screen.COMMON, "deleted");
    public static final ResponseCode FETCHED = ResponseCode.success(Screen.COMMON, "fetched");

    /** A constraint without its own code; message args: {0} field, {1} the validator's text. */
    public static final ResponseCode FIELD_INVALID = ResponseCode.field(Screen.COMMON, "field_invalid");
    /** The body is not readable JSON, or a value has the wrong type. */
    public static final ResponseCode MALFORMED_REQUEST = ResponseCode.field(Screen.COMMON, "malformed_request");

    /** The database refused the change (a unique or foreign key rule). */
    public static final ResponseCode DATA_CONFLICT = ResponseCode.rule(Screen.COMMON, "data_conflict");

    public static final ResponseCode INTERNAL_ERROR = ResponseCode.error(Screen.COMMON, "internal_error");
    public static final ResponseCode SERVICE_UNAVAILABLE = ResponseCode.error(Screen.COMMON, "service_unavailable");
    public static final ResponseCode UNAUTHORIZED = ResponseCode.error(Screen.COMMON, "unauthorized");
    public static final ResponseCode ADMIN_LOGIN_REQUIRED = ResponseCode.error(Screen.COMMON, "admin_login_required");
    public static final ResponseCode FORBIDDEN = ResponseCode.error(Screen.COMMON, "forbidden");
    public static final ResponseCode ENDPOINT_NOT_FOUND = ResponseCode.error(Screen.COMMON, "endpoint_not_found");
    public static final ResponseCode METHOD_NOT_ALLOWED = ResponseCode.error(Screen.COMMON, "method_not_allowed");
    public static final ResponseCode UNSUPPORTED_MEDIA_TYPE = ResponseCode.error(Screen.COMMON, "unsupported_media_type");
    /** Request body over the limit (the same message as the gateway's 413). */
    public static final ResponseCode PAYLOAD_TOO_LARGE = ResponseCode.error(Screen.COMMON, "payload_too_large");

    private CommonCodes() {
    }
}
