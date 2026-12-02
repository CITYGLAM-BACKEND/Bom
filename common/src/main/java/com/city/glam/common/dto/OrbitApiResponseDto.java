package com.city.glam.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Objects;

/**
 * Common envelope of every City Glam API response, successful or not.
 *
 * <pre>
 * { "status": 1, "httpStatus": 201, "code": "orbit:master_data:continent:continent_form:continent_created", "message": "Continent created", "data": {...}, "timestamp": "..." }
 * { "status": 4, "httpStatus": 409, "code": "orbit:master_data:continent:continent_form:continent_already_exists", "message": "A continent with code AFRICA already exists", ... }
 * { "status": 3, "httpStatus": 400, "code": "orbit:master_data:continent:continent_form:code_invalid", "message": "...",
 *   "error": { "fieldErrors": [ { "field": "code", "code": "orbit:master_data:continent:continent_form:code_invalid", "message": "..." } ] } }
 * </pre>
 *
 * The message is never hard-coded: services build this record through {@code ApiResponses}, which reads the text of
 * the code from the message cache (loaded from the database).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "ApiResponse", description = "Common envelope for successful and failed API responses")
public record OrbitApiResponseDto<T>(
        @Schema(description = "1 = success, 2 = error, 3 = field-level validation error, 4 = center-level validation message",
                example = "1", type = "integer", allowableValues = {"1", "2", "3", "4"})
        OrbitResponseStatus status,

        @Schema(description = "HTTP status code", example = "200")
        int httpStatus,

        @Schema(description = "Key of the response message: application:module:page:component:name (its Redis key without cityglam:messages: and the language)", example = "orbit:settings:applications:application_list:application_in_use")
        String code,

        @Schema(description = "Text of the code in the client's language, from the database", example = "Request completed")
        String message,

        @Schema(description = "Response payload; present for successful responses")
        T data,

        @Schema(description = "Error payload; present for field validation errors")
        OrbitApiErrorDto error,

        @Schema(description = "Time when the response was created (UTC)")
        Instant timestamp) {

    public OrbitApiResponseDto {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(timestamp, "timestamp");
    }

    public static <T> OrbitApiResponseDto<T> of(OrbitResponseStatus status, int httpStatus, String code, String message,
                                           T data, OrbitApiErrorDto error) {
        return new OrbitApiResponseDto<>(status, httpStatus, code, message, data, error, Instant.now());
    }
}
