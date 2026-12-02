package com.city.glam.common.web;

import com.city.glam.common.code.OrbitResponseCode;
import com.city.glam.common.dto.OrbitApiErrorDto;
import com.city.glam.common.dto.OrbitApiResponseDto;
import com.city.glam.common.dto.OrbitFieldErrorDto;
import com.city.glam.common.dto.OrbitResponseStatus;
import com.city.glam.common.message.OrbitMessageReader;
import com.city.glam.common.message.OrbitResolvedMessage;
import com.city.glam.common.message.OrbitScreen;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Locale;

/**
 * Builds every {@link OrbitApiResponseDto} of a servlet service from a {@link OrbitResponseCode} and the HTTP status:
 * <ul>
 *   <li>{@code code} = the code's key, e.g. {@code orbit:settings:applications:application_list:application_in_use}
 *       (the same key its texts have in Redis);</li>
 *   <li>{@code message} = its text in the client's language (Accept-Language, else the default language), read from
 *       Redis on the code's own screen, else on ORBIT/COMMON/COMMON/COMMON, else the key itself;</li>
 *   <li>{@code status} = the code's status (1-4).</li>
 * </ul>
 * Methods without a request argument use the current request.
 */
public class OrbitApiResponses {

    private final OrbitMessageReader messages;

    public OrbitApiResponses(OrbitMessageReader messages) {
        this.messages = messages;
    }

    // ---------------------------------------------------------------- success (HTTP 2xx)

    public <T> OrbitApiResponseDto<T> success(OrbitResponseCode code, HttpStatus http, T data) {
        return success(currentRequest(), code, http, data);
    }

    public <T> OrbitApiResponseDto<T> success(HttpServletRequest request, OrbitResponseCode code, HttpStatus http, T data) {
        if (!http.is2xxSuccessful()) {
            throw new IllegalArgumentException("A successful response needs a 2xx status, got " + http);
        }
        return build(request, code, http, data);
    }

    // ---------------------------------------------------------------- failures

    /** A failed check, e.g. {@code failure(ContinentCodes.ALREADY_EXISTS, HttpStatus.CONFLICT, code)}; args fill {0}, {1} ... */
    public <T> OrbitApiResponseDto<T> failure(OrbitResponseCode code, HttpStatus http, Object... args) {
        return failure(currentRequest(), code, http, args);
    }

    public <T> OrbitApiResponseDto<T> failure(HttpServletRequest request, OrbitResponseCode code, HttpStatus http, Object... args) {
        if (http.is2xxSuccessful()) {
            throw new IllegalArgumentException("A failed response needs a non-2xx status, got " + http);
        }
        return build(request, code, http, null, args);
    }

    /** One invalid field: its code's key and text. */
    public OrbitFieldErrorDto field(HttpServletRequest request, String field, OrbitResponseCode code, Object... args) {
        return new OrbitFieldErrorDto(field, code.key(), message(request, code, args).text());
    }

    /** Status 3, HTTP 400; code and message are those of the first invalid field. */
    public <T> OrbitApiResponseDto<T> fieldErrors(HttpServletRequest request, List<OrbitFieldErrorDto> fieldErrors) {
        if (fieldErrors == null || fieldErrors.isEmpty()) {
            throw new IllegalArgumentException("A field validation response needs at least one field error");
        }
        OrbitFieldErrorDto first = fieldErrors.getFirst();
        return OrbitApiResponseDto.of(OrbitResponseStatus.FIELD_VALIDATION_ERROR, HttpStatus.BAD_REQUEST.value(), first.code(),
                first.message(), null, OrbitApiErrorDto.ofFields(fieldErrors));
    }

    // ---------------------------------------------------------------- helpers

    /** HTTP status of the response = the body's httpStatus. */
    public static <T> ResponseEntity<OrbitApiResponseDto<T>> toEntity(OrbitApiResponseDto<T> body) {
        return ResponseEntity.status(body.httpStatus()).body(body);
    }

    /** The code's text in the client's language; the key itself when there is no text yet. */
    public OrbitResolvedMessage message(HttpServletRequest request, OrbitResponseCode code, Object... args) {
        OrbitResolvedMessage resolved = messages.resolve(code.name(), code.screen(), locale(request), args);
        return resolved.text() == null || resolved.text().equals(code.name())
                ? new OrbitResolvedMessage(code.key(), resolved.status(), resolved.source()) : resolved;
    }

    public static OrbitScreen screen(HttpServletRequest request) {
        return request == null ? null : OrbitScreen.fromHeaders(request::getHeader);
    }

    /** The Accept-Language language; {@code null} (= default language) when the client sends none. */
    public static Locale locale(HttpServletRequest request) {
        return request == null || request.getHeader(HttpHeaders.ACCEPT_LANGUAGE) == null ? null : request.getLocale();
    }

    private <T> OrbitApiResponseDto<T> build(HttpServletRequest request, OrbitResponseCode code, HttpStatus http, T data, Object... args) {
        return OrbitApiResponseDto.of(code.status(), http.value(), code.key(), message(request, code, args).text(), data, null);
    }

    private static HttpServletRequest currentRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        return attributes instanceof ServletRequestAttributes servlet ? servlet.getRequest() : null;
    }
}
